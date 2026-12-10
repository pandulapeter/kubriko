/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.commands.project.GetKubrikoApi
import com.pandulapeter.kubrikoCreator.project.KubrikoArtifact
import com.pandulapeter.kubrikoCreator.project.VersionCatalog
import com.pandulapeter.kubrikoCreator.testing.creatorDirectory
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KubrikoApiTest {
    private val home = createTempDirectory().toFile()
    private val cache = File(home, "cache")
    private val downloads = mutableListOf<String>()

    @AfterTest
    fun tearDown() {
        home.deleteRecursively()
    }

    private fun sourcesJar(file: File, vararg sources: Pair<String, String>) = file.also { jar ->
        jar.parentFile.mkdirs()
        ZipOutputStream(jar.outputStream()).use { zip ->
            sources.forEach { (path, text) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
    }

    @Test
    fun theOverviewKeepsHowToUseKubrikoAndLeavesOutHowTheRepositoryIsBuilt() {
        val overview = KubrikoApi.overviewOf("# CLAUDE.md\n## Build, run, test\ngradlew\n## Core architecture\nManagers\n## Tools\ndebug\n## Common patterns\nActor\n## Performance\nfast")
        assertEquals("## Core architecture\nManagers\n\n## Common patterns\nActor", overview)
        assertTrue(KubrikoApi.overview.contains("ActorManager"))
    }

    @Test
    fun aHeadingQuotedInsideALineIsNotTakenForTheHeading() {
        val overview = KubrikoApi.overviewOf("Keep \"## Core architecture\" and \"## Tools\" as headings.\n## Core architecture\nSee `## Tools`.\n## Tools\ndebug")
        assertEquals("## Core architecture\nSee `## Tools`.", overview)
    }

    @Test
    fun theOverviewOfTheRootClaudeMdHasBothSections() {
        val claudeMd = File(creatorDirectory().parentFile, "CLAUDE.md")
        assertTrue(claudeMd.isFile, claudeMd.absolutePath)
        val overview = KubrikoApi.overviewOf(claudeMd.readText())
        assertTrue(overview.startsWith("## Core architecture"))
        assertContains(overview, "ActorManager")
        assertContains(overview, "## Common patterns")
        assertContains(overview, "class MyManager")
        assertContains(overview, "gameTest(")
        assertFalse("## Tools" in overview)
        assertFalse("## Conventions" in overview)
        assertFalse("## Performance" in overview)
        assertFalse("## Known platform limitations" in overview)
    }

    @Test
    fun aClassIsFoundInMavenLocalsSourcesJarEngineFirst() {
        sourcesJar(
            File(home, ".m2/repository/io/github/pandulapeter/kubriko/engine/1.0.0/engine-1.0.0-sources.jar"),
            "commonMain/com/pandulapeter/kubriko/actor/body/BoxBody.kt" to "/** A box. */\nclass BoxBody(\n    initialPosition: SceneOffset,\n)",
            "commonMain/com/pandulapeter/kubriko/actor/body/PointBody.kt" to "open class PointBody",
        )
        val sources = offlineSources()
        val found = sources.find("BoxBody", "1.0.0").found!!
        assertEquals(KubrikoArtifact.ENGINE, found.artifact)
        assertContains(found.text, "/** A box. */")
        assertEquals("open class PointBody", sources.find("PointBody", "1.0.0").found?.text)
        assertEquals(emptyList(), sources.find("PointBody", "1.0.0").unreadable)
        assertFalse(downloads.any { "/engine/" in it })
    }

    @Test
    fun aSearchThatFindsNothingNamesTheLibrariesItCouldNotRead() {
        sourcesJar(File(home, ".m2/repository/io/github/pandulapeter/kubriko/engine/1.0.0/engine-1.0.0-sources.jar"), "commonMain/BoxBody.kt" to "class BoxBody")
        File(home, ".m2/repository/io/github/pandulapeter/kubriko/plugin-physics/1.0.0/plugin-physics-1.0.0-sources.jar").apply { parentFile.mkdirs() }.writeText("Not a jar.")
        val search = offlineSources().find("Missing", "1.0.0")
        assertNull(search.found)
        assertEquals(KubrikoArtifact.entries - KubrikoArtifact.ENGINE, search.unreadable)
    }

    @Test
    fun eachSearchReadsTheVersionItIsGiven() {
        sourcesJar(File(home, ".m2/repository/io/github/pandulapeter/kubriko/engine/1.0.0/engine-1.0.0-sources.jar"), "commonMain/Old.kt" to "class Old")
        sourcesJar(File(home, ".m2/repository/io/github/pandulapeter/kubriko/engine/2.0.0/engine-2.0.0-sources.jar"), "commonMain/New.kt" to "class New")
        val sources = offlineSources()
        assertEquals("class Old", sources.find("Old", "1.0.0").found?.text)
        assertNull(sources.find("Old", "2.0.0").found)
        assertEquals("class New", sources.find("New", "2.0.0").found?.text)
    }

    @Test
    fun aSourcesJarNotDownloadedYetIsFetchedFromMavenCentralOnce() {
        val served = sourcesJar(File(home, "served.jar"), "commonMain/Physics.kt" to "interface RigidBody")
        val sources = KubrikoSources(cache, home) { url, target ->
            downloads += url
            if ("plugin-physics" in url) served.copyTo(target, overwrite = true) else throw IOException("Not found.")
        }
        assertEquals(KubrikoArtifact.PHYSICS, sources.find("RigidBody", "1.0.0").found?.artifact)
        assertTrue("https://repo1.maven.org/maven2/io/github/pandulapeter/kubriko/plugin-physics/1.0.0/plugin-physics-1.0.0-sources.jar" in downloads)
        val count = downloads.size
        assertEquals(KubrikoArtifact.PHYSICS, sources.find("RigidBody", "1.0.0").found?.artifact)
        assertEquals(count, downloads.size)
    }

    @Test
    fun aFailedDownloadIsTriedAgainOnlyAfterAWhile() {
        var now = 0L
        val sources = KubrikoSources(cache, home, { now }) { url, _ ->
            downloads += url
            throw IOException("Offline.")
        }
        sources.find("Missing", "1.0.0")
        assertEquals(KubrikoArtifact.entries.size, downloads.size)
        now += KubrikoSources.RETRY_FAILED_DOWNLOAD_AFTER.toNanos() - 1
        assertEquals(KubrikoArtifact.entries, sources.find("Missing", "1.0.0").unreadable)
        assertEquals(KubrikoArtifact.entries.size, downloads.size)
        now += 1
        sources.find("Missing", "1.0.0")
        assertEquals(2 * KubrikoArtifact.entries.size, downloads.size)
    }

    @Test
    fun aDownloadThatFailsMidwayLeavesNothingInTheCache() {
        val sources = KubrikoSources(cache, home) { _, target ->
            target.writeText("half of a jar")
            throw IOException("Connection reset.")
        }
        assertEquals(KubrikoArtifact.entries, sources.find("Kubriko", "1.0.0").unreadable)
        assertEquals(emptyList(), cache.listFiles().orEmpty().map { it.name })
    }

    @Test
    fun theToolReadsTheProjectsKubrikoVersionAndSaysWhenItsSourcesCannotBeRead() {
        sourcesJar(File(home, ".m2/repository/io/github/pandulapeter/kubriko/engine/0.9.0/engine-0.9.0-sources.jar"), "commonMain/BoxBody.kt" to "class BoxBody")
        val project = File(home, "project")
        File(project, VersionCatalog.FILE).apply { parentFile.mkdirs() }.writeText("[versions]\nkubriko = \"0.9.0\"\n")
        val sources = offlineSources()
        assertEquals("engine: commonMain/BoxBody.kt\n\nclass BoxBody", GetKubrikoApi.sourceOf("BoxBody", project, "1.0.0", sources))
        val missing = GetKubrikoApi.sourceOf("Missing", project, "1.0.0", sources)
        assertContains(missing, "Couldn't read the sources of these Kubriko 0.9.0 libraries")
        assertContains(missing, "plugin-physics")
        assertFalse("engine," in missing)
        val withoutCatalog = GetKubrikoApi.sourceOf("BoxBody", File(home, "other"), "1.0.0", sources)
        assertContains(withoutCatalog, "Couldn't read the sources of these Kubriko 1.0.0 libraries")
        assertContains(withoutCatalog, "downloaded: engine,")
    }

    private fun offlineSources() = KubrikoSources(cache, home) { url, _ ->
        downloads += url
        throw IOException("Offline.")
    }
}
