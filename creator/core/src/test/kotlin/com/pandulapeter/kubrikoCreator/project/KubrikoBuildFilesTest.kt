/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import org.junit.Assume.assumeTrue
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KubrikoBuildFilesTest {
    private val root = createTempDirectory().toFile()
    private val catalog = File(root, KubrikoBuildFiles.CATALOG_FILE)
    private val build = File(root, KubrikoBuildFiles.BUILD_FILE)
    private val settings = File(root, KubrikoBuildFiles.SETTINGS_FILE)

    init {
        catalog.parentFile.mkdirs()
        catalog.writeText(CATALOG)
        build.writeText(BUILD)
        settings.writeText(SETTINGS)
        source("Game.kt", "import com.pandulapeter.kubriko.Kubriko\nimport com.pandulapeter.kubriko.collision.CollisionManager\nimport com.pandulapeter.kubriko.creator.CreatorEntryPoint\n")
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun source(name: String, text: String) = File(root, "src/commonMain/kotlin/com/example/game/$name").apply {
        parentFile.mkdirs()
        writeText(text)
    }

    private fun sync(version: String = "0.9.0", useMavenLocal: Boolean = false) = KubrikoBuildFiles(root, version, useMavenLocal).sync()

    @Test
    fun filesInTheTemplatesShapeNeedNothingWhenTheyMatchTheCode() {
        assertEquals(KubrikoBuildFileChanges(version = "0.9.0"), sync())
        assertEquals(CATALOG, catalog.readText())
        assertEquals(BUILD, build.readText())
        assertEquals(SETTINGS, settings.readText())
    }

    @Test
    fun whatItChangesIsCreatorsOwnWhoeverChangedTheSources() {
        source("Ball.kt", "val x = com.pandulapeter.kubriko.physics.RigidBody::class\n")
        val ownWrites = OwnWrites().apply { writer = OwnWrites.USER }
        KubrikoBuildFiles(root, "0.9.0", useMavenLocal = false, ownWrites = ownWrites).sync()
        assertEquals(listOf(build, catalog).associate { it.relativeTo(root).invariantSeparatorsPath to setOf(OwnWrites.CREATOR) }, ownWrites.writersSince(0, root))
        assertTrue(ownWrites.isAsLastWritten(build))
        assertFalse(build.absoluteFile in ownWrites.recordedSince(0), "The build is only read again because the watcher reports it.")
    }

    @Test
    fun aLibraryNothingUsesIsRemovedFromTheBuildAndTheCatalog() {
        source("Game.kt", "import com.pandulapeter.kubriko.Kubriko\nimport com.pandulapeter.kubriko.creator.CreatorEntryPoint\n")
        assertEquals(listOf("plugin-collision"), sync()?.removedArtifacts)
        assertFalse("collision" in build.readText())
        assertFalse("collision" in catalog.readText())
        assertContains(build.readText(), "            implementation(libs.compose.resources)\n            implementation(libs.kubriko.creatorApi)\n")
    }

    @Test
    fun aLibraryTheCodeStartsUsingIsAddedInOrder() {
        source("Ball.kt", "import com.pandulapeter.kubriko.keyboardInput.KeyboardInputAware\nval x = com.pandulapeter.kubriko.physics.RigidBody::class\n")
        assertEquals(listOf("plugin-keyboard-input", "plugin-physics"), sync()?.addedArtifacts)
        assertContains(
            build.readText(),
            "            implementation(libs.kubriko.engine)\n            implementation(libs.kubriko.keyboardInput)\n            implementation(libs.kubriko.physics)\n        }\n",
        )
        assertContains(
            catalog.readText(),
            "kubriko-engine = { group = \"io.github.pandulapeter.kubriko\", name = \"engine\", version.ref = \"kubriko\" }\n" +
                "kubriko-keyboardInput = { group = \"io.github.pandulapeter.kubriko\", name = \"plugin-keyboard-input\", version.ref = \"kubriko\" }\n" +
                "kubriko-physics = { group = \"io.github.pandulapeter.kubriko\", name = \"plugin-physics\", version.ref = \"kubriko\" }\n\n[plugins]",
        )
    }

    @Test
    fun aLibraryTheBuildNamesButTheCatalogLacksIsAddedToTheCatalog() {
        catalog.writeText(CATALOG.lines().filterNot { it.startsWith("kubriko-collision") }.joinToString("\n"))
        assertEquals(KubrikoBuildFileChanges(version = "0.9.0"), sync())
        assertEquals(CATALOG, catalog.readText())
        assertEquals(BUILD, build.readText())
    }

    @Test
    fun aCatalogThatCantBeWrittenKeepsTheBuildFromNamingWhatItLacks() {
        source("Ball.kt", "val x = com.pandulapeter.kubriko.physics.RigidBody::class\n")
        withoutWriting(catalog.parentFile) { sync() }
        assertEquals(BUILD, build.readText())
        assertEquals(listOf("plugin-physics"), sync()?.addedArtifacts)
        assertContains(catalog.readText(), "kubriko-physics = ")
        assertContains(build.readText(), "libs.kubriko.physics")
    }

    @Test
    fun aBuildFileThatCantBeWrittenKeepsTheEntriesItNames() {
        source("Game.kt", "import com.pandulapeter.kubriko.Kubriko\nimport com.pandulapeter.kubriko.physics.RigidBody\nimport com.pandulapeter.kubriko.creator.CreatorEntryPoint\n")
        withoutWriting(root) { sync() }
        assertEquals(BUILD, build.readText())
        assertContains(catalog.readText(), "kubriko-collision = ")
        assertContains(catalog.readText(), "kubriko-physics = ")
        sync()
        assertFalse("collision" in build.readText())
        assertFalse("collision" in catalog.readText())
        assertContains(build.readText(), "libs.kubriko.physics")
    }

    /**
     * Runs [change], which fails, while no file can be made in [folder], as every write needs.
     */
    private fun withoutWriting(folder: File, change: () -> Unit) {
        assumeTrue("Windows doesn't keep a folder from being written this way.", folder.setWritable(false) && !Files.isWritable(folder.toPath()))
        try {
            assertFailsWith<IOException> { change() }
        } finally {
            folder.setWritable(true)
        }
    }

    @Test
    fun librariesTheCreatorDoesNotKnowAndOtherReferencesStay() {
        catalog.writeText(CATALOG.replace("[plugins]", "kubriko-debugMenu = { group = \"io.github.pandulapeter.kubriko\", name = \"tool-debug-menu\", version.ref = \"kubriko\" }\n\n[plugins]"))
        build.writeText(BUILD.replace("        }\n    }\n}", "        }\n        getByName(\"desktopMain\").dependencies {\n            implementation(libs.kubriko.debugMenu)\n            runtimeOnly(libs.kubriko.collision)\n        }\n    }\n}"))
        source("Game.kt", "import com.pandulapeter.kubriko.Kubriko\nimport com.pandulapeter.kubriko.creator.CreatorEntryPoint\n")
        assertEquals(KubrikoBuildFileChanges(version = "0.9.0"), sync())
        assertContains(build.readText(), "implementation(libs.kubriko.debugMenu)")
        assertContains(build.readText(), "runtimeOnly(libs.kubriko.collision)")
        assertFalse("implementation(libs.kubriko.collision)" in build.readText())
        assertContains(catalog.readText(), "kubriko-collision = ")
        assertContains(catalog.readText(), "kubriko-debugMenu = ")
    }

    @Test
    fun anOlderKubrikoVersionIsRaisedToTheCreatorsOwn() {
        val changes = sync(version = "1.2.0")
        assertEquals("0.9.0", changes?.previousVersion)
        assertEquals("1.2.0", changes?.version)
        assertContains(catalog.readText(), "kubriko = \"1.2.0\"\n")
    }

    @Test
    fun aNewerKubrikoVersionIsKept() {
        val changes = sync(version = "0.8.5")
        assertNull(changes?.previousVersion)
        assertTrue(changes?.isNewerThanCreator == true)
        assertContains(catalog.readText(), "kubriko = \"0.9.0\"\n")
    }

    @Test
    fun aDevelopmentBuildAddsMavenLocalAndAReleaseRemovesIt() {
        sync(version = "0.9.0-creator", useMavenLocal = true)
        assertContains(catalog.readText(), "kubriko = \"0.9.0-creator\"\n")
        assertContains(settings.readText(), "    repositories {\n${KubrikoBuildFiles.MAVEN_LOCAL_REPOSITORY}        google()\n")
        sync(version = "0.9.0-creator", useMavenLocal = true)
        assertEquals(1, settings.readText().split("mavenLocal").size - 1)
        assertEquals("0.9.0-creator", sync(version = "0.9.0")?.previousVersion)
        assertEquals(SETTINGS, settings.readText())
    }

    @Test
    fun aProjectIsNeverMovedToAVersionThatCantBeDownloaded() {
        sync(version = "0.9.1-creator", useMavenLocal = true)
        val settingsWithMavenLocal = settings.readText()
        val changes = KubrikoBuildFiles(root, "0.9.1", useMavenLocal = false, isAvailable = { it != "0.9.1" }).sync()
        assertEquals("0.9.1", changes?.unavailableVersion)
        assertEquals("0.9.1-creator", changes?.version)
        assertNull(changes?.previousVersion)
        assertFalse(changes?.isNewerThanCreator == true)
        assertContains(catalog.readText(), "kubriko = \"0.9.1-creator\"\n")
        assertEquals(settingsWithMavenLocal, settings.readText())
        assertNull(KubrikoBuildFiles(root, "0.9.1-creator", useMavenLocal = true, isAvailable = { false }).sync()?.unavailableVersion)
    }

    @Test
    fun aProjectWithWindowsLineBreaksKeepsThemAndIsNotRewritten() {
        val files = listOf(catalog, build, settings)
        files.forEach { it.writeText(it.readText().replace("\n", "\r\n")) }
        files.forEach { it.setLastModified(1_000_000_000_000) }
        val texts = files.map { it.readText() }
        assertEquals(KubrikoBuildFileChanges(version = "0.9.0"), sync())
        assertEquals(texts, files.map { it.readText() })
        assertEquals(files.map { 1_000_000_000_000 }, files.map { it.lastModified() })
        source("Ball.kt", "import com.pandulapeter.kubriko.keyboardInput.KeyboardInputAware\n")
        assertEquals(listOf("plugin-keyboard-input"), sync()?.addedArtifacts)
        files.forEach { file ->
            assertContains(file.readText(), "\r\n")
            assertFalse(Regex("(?<!\r)\n").containsMatchIn(file.readText()), file.name)
        }
        assertContains(build.readText(), "implementation(libs.kubriko.keyboardInput)\r\n")
    }

    @Test
    fun filesMixingLineBreaksKeepThem() {
        val files = listOf(catalog, build)
        files.forEach { it.writeText(it.readText().replaceFirst("\n", "\r\n")) }
        source("Ball.kt", "import com.pandulapeter.kubriko.keyboardInput.KeyboardInputAware\n")
        assertEquals(listOf("plugin-keyboard-input"), sync()?.addedArtifacts)
        assertEquals(listOf(1, 1), files.map { it.readText().split("\r\n").size - 1 })
    }

    @Test
    fun theMavenLocalBlockIsFoundInWindowsSettings() {
        settings.writeText(SETTINGS.replace("\n", "\r\n"))
        sync(version = "0.9.0-creator", useMavenLocal = true)
        sync(version = "0.9.0-creator", useMavenLocal = true)
        assertEquals(1, settings.readText().split("mavenLocal").size - 1)
        sync(version = "0.9.0")
        assertEquals(SETTINGS.replace("\n", "\r\n"), settings.readText())
    }

    @Test
    fun theAudioPluginBringsJitPackForItsMp3DecoderAndTakesItAlongWhenItGoes() {
        val audio = source("GeneratedAudio.kt", "import com.pandulapeter.kubriko.audioPlayback.MusicManager\n")
        sync(version = "0.9.0-creator", useMavenLocal = true)
        assertContains(
            settings.readText(),
            "    repositories {\n${KubrikoBuildFiles.MAVEN_LOCAL_REPOSITORY}        google()\n        mavenCentral()\n${KubrikoBuildFiles.JITPACK_REPOSITORY}    }\n",
        )
        sync(version = "0.9.0-creator", useMavenLocal = true)
        assertEquals(1, settings.readText().split("jitpack").size - 1)
        audio.delete()
        sync(version = "0.9.0")
        assertEquals(SETTINGS, settings.readText())
    }

    @Test
    fun filesThatDoNotLookLikeTheTemplatesAreLeftAlone() {
        build.writeText(BUILD.replace("commonMain.dependencies {", "dependencies {"))
        source("Ball.kt", "import com.pandulapeter.kubriko.physics.RigidBody\n")
        assertEquals(KubrikoBuildFileChanges(version = "0.9.0", missingArtifacts = listOf("plugin-physics")), sync(version = "1.2.0"))
        assertContains(catalog.readText(), "kubriko = \"0.9.0\"\n")
        catalog.writeText(CATALOG.replace("kubriko = \"0.9.0\"\n", ""))
        assertNull(sync())
        catalog.delete()
        assertNull(sync())
    }

    @Test
    fun dependenciesAreAddedHoweverTheirSourceSetIsOpened() {
        source("Ball.kt", "import com.pandulapeter.kubriko.physics.RigidBody\n")
        val nested = "            dependencies {\n                implementation(libs.kubriko.engine)\n            }\n"
        listOf("commonMain {", "val commonMain by getting {", "getByName(\"commonMain\") {", "named(\"commonMain\") {").forEach { opening ->
            build.writeText("kotlin {\n    sourceSets {\n        commonTest {\n$nested        }\n        $opening\n            languageSettings.progressiveMode = true\n$nested        }\n    }\n}\n")
            assertEquals(listOf("plugin-collision", "plugin-physics", "tool-creator-api"), sync()?.addedArtifacts, opening)
            val (test, main) = build.readText().split(opening)
            assertFalse("physics" in test, opening)
            assertContains(main, "                implementation(libs.kubriko.engine)\n                implementation(libs.kubriko.physics)\n            }\n")
        }
    }

    @Test
    fun aGameInAModuleOfItsOwnChangesOnlyThatModulesBuild() {
        val project = MultiModuleProject()
        assertEquals(KubrikoBuildFileChanges(version = "0.9.0"), project.sync(), "What another module hands on is there already.")
        project.source("gameplay", "Ball.kt", "import com.pandulapeter.kubriko.physics.RigidBody\nimport com.pandulapeter.kubriko.sprites.SpriteManager\n")
        assertEquals(listOf("plugin-physics", "plugin-sprites"), project.sync()?.addedArtifacts, "Content hands no sprites on, though it uses them.")
        assertContains(project.gameplay.readText(), "            implementation(libs.kubriko.creatorApi)\n            implementation(libs.kubriko.physics)\n            implementation(libs.kubriko.sprites)\n")
        assertEquals(project.others, project.others.keys.associateWith { File(root, it).readText() })
        assertEquals(setOf(KubrikoBuildFiles.CATALOG_FILE, "gameplay/build.gradle.kts", KubrikoBuildFiles.SETTINGS_FILE), KubrikoBuildFiles.pathsIn(root, SOURCES))
        assertEquals(listOf("gameplay", "content", "content/render-data"), ModuleDependencies(root).modulesOf("gameplay", "commonMain"))
    }

    @Test
    fun jitPackStaysWhileAnotherModulePlaysSounds() {
        val project = MultiModuleProject()
        project.source("gameplay", "Sounds.kt", "import com.pandulapeter.kubriko.audioPlayback.MusicManager\n")
        project.sync()
        assertContains(settings.readText(), KubrikoBuildFiles.JITPACK_REPOSITORY)
        val content = File(root, "content/build.gradle.kts")
        content.writeText(content.readText().replace("implementation(libs.kubriko.sprites)", "implementation(libs.kubriko.audioPlayback)"))
        project.source("gameplay", "Sounds.kt", "class Sounds\n")
        assertEquals(listOf("plugin-audio-playback"), project.sync()?.removedArtifacts)
        assertContains(settings.readText(), KubrikoBuildFiles.JITPACK_REPOSITORY)
        content.writeText(content.readText().replace("            implementation(libs.kubriko.audioPlayback)\n", ""))
        project.sync()
        assertEquals(SETTINGS, settings.readText())
    }

    @Test
    fun jitPackStaysWhileAnApiLineHandsTheAudioPluginOn() {
        source("Sounds.kt", "import com.pandulapeter.kubriko.audioPlayback.MusicManager\n")
        sync()
        build.writeText(build.readText().replace("implementation(libs.kubriko.audioPlayback)", "api(libs.kubriko.audioPlayback)"))
        source("Sounds.kt", "class Sounds\n")
        sync()
        assertContains(build.readText(), "api(libs.kubriko.audioPlayback)")
        assertContains(settings.readText(), KubrikoBuildFiles.JITPACK_REPOSITORY)
    }

    @Test
    fun whatCommonCodeUsesGoesToCommonCodeWhereTheGameIsElsewhere() {
        File(root, "src").deleteRecursively()
        File(root, "src/desktopMain/kotlin/Game.kt").apply { parentFile.mkdirs() }.writeText("import com.pandulapeter.kubriko.sprites.SpriteManager\n")
        File(root, "src/commonMain/kotlin/Ball.kt").apply { parentFile.mkdirs() }.writeText("import com.pandulapeter.kubriko.physics.RigidBody\nimport com.pandulapeter.kubriko.collision.Collidable\n")
        build.writeText(DESKTOP_BUILD)
        fun sync() = KubrikoBuildFiles(root, "0.9.0", useMavenLocal = false, sourceDirectory = "src/desktopMain/kotlin").sync()
        assertEquals(listOf("plugin-collision", "plugin-physics", "plugin-sprites", "tool-creator-api"), sync()?.addedArtifacts)
        assertEquals(
            DESKTOP_BUILD
                .replace("            api(libs.kubriko.engine)\n", "            api(libs.kubriko.engine)\n            implementation(libs.kubriko.collision)\n            implementation(libs.kubriko.physics)\n")
                .replace("            implementation(libs.kubriko.collision)\n        }\n    }", "            implementation(libs.kubriko.collision)\n            implementation(libs.kubriko.creatorApi)\n            implementation(libs.kubriko.sprites)\n        }\n    }"),
            build.readText(),
            "The desktop's own line stays, since it takes nothing from what the common code needs.",
        )
        assertEquals(KubrikoBuildFileChanges(version = "0.9.0"), sync())
    }

    @Test
    fun whatTheDesktopCodeDependsOnIsFollowed() {
        build.writeText(DESKTOP_BUILD.replace("implementation(libs.kubriko.collision)", "implementation(projects.kubriko)"))
        File(root, ".kubriko").mkdirs()
        File(root, "kubriko/build.gradle.kts").apply { parentFile.mkdirs() }.writeText("dependencies {\n    api(libs.kubriko.physics)\n}\n")
        val dependencies = ModuleDependencies(root)
        assertEquals(listOf("", "kubriko"), dependencies.modulesOf("", "desktopMain"))
        assertEquals(listOf(""), dependencies.modulesOf("", "commonMain"))
        assertTrue(dependencies.isHandedOn("", "desktopMain", listOf("libs.kubriko.physics")))
        build.writeText(build.readText().replace("implementation(projects.kubriko)", "compileOnly(projects.kubriko)"))
        assertEquals(listOf("", "kubriko"), dependencies.modulesOf("", "desktopMain"))
        assertFalse(dependencies.isHandedOn("", "desktopMain", listOf("libs.kubriko.physics")), "It isn't there when the game runs.")
    }

    @Test
    fun whatAnotherModuleMayUseIsKept() {
        val project = MultiModuleProject()
        project.source("gameplay", "Game.kt", "import com.pandulapeter.kubriko.Kubriko\n")
        assertEquals(KubrikoBuildFileChanges(version = "0.9.0"), project.sync(), "Its api line stays, and the shell's own keyboard entry too.")
        assertContains(project.gameplay.readText(), "api(libs.kubriko.collision)")
        assertContains(catalog.readText(), "kubriko-keyboardInput = ")
        project.source("gameplay", "Ball.kt", "import com.pandulapeter.kubriko.physics.RigidBody\nimport com.pandulapeter.kubriko.sprites.SpriteManager\n")
        project.sync()
        project.source("gameplay", "Ball.kt", "class Ball\n")
        assertEquals(listOf("plugin-physics", "plugin-sprites"), project.sync()?.removedArtifacts)
        assertFalse("physics" in catalog.readText())
        assertContains(catalog.readText(), "kubriko-sprites = ", message = "Content names it.")
    }

    @Test
    fun aModuleThatIsNotMultiplatformHasItsOwnDependencies() {
        build.delete()
        File(root, "game/build.gradle.kts").apply { parentFile.mkdirs() }.writeText("dependencies {\n    implementation(libs.kubriko.engine)\n}\n")
        File(root, "game/src/main/kotlin/Game.kt").apply { parentFile.mkdirs() }.writeText("import com.pandulapeter.kubriko.physics.RigidBody\n")
        KubrikoBuildFiles(root, "0.9.0", useMavenLocal = false, sourceDirectory = "game/src/main/kotlin").sync()
        assertEquals("dependencies {\n    implementation(libs.kubriko.creatorApi)\n    implementation(libs.kubriko.engine)\n    implementation(libs.kubriko.physics)\n}\n", File(root, "game/build.gradle.kts").readText())
    }

    @Test
    fun aBundleCountsAsWhatItHolds() {
        catalog.writeText(CATALOG.replace("[plugins]", "[bundles]\nkubriko = [\"kubriko-engine\", \"kubriko-collision\"]\n\n[plugins]"))
        build.writeText(BUILD.replace("implementation(libs.kubriko.collision)", "implementation(libs.bundles.kubriko)").replace("            implementation(libs.kubriko.engine)\n", ""))
        val text = build.readText()
        assertEquals(KubrikoBuildFileChanges(version = "0.9.0"), sync())
        source("Game.kt", "import com.pandulapeter.kubriko.Kubriko\n")
        assertEquals(KubrikoBuildFileChanges(version = "0.9.0"), sync())
        assertEquals(text, build.readText())
        assertContains(catalog.readText(), "kubriko-collision = ")
    }

    /**
     * A game laid out by hand: its code in `gameplay`, on a `content` module handing on a data module with the engine, beside a shell.
     */
    private inner class MultiModuleProject {
        val gameplay = File(root, "gameplay/build.gradle.kts")
        val others = mapOf(
            "build.gradle.kts" to "plugins {\n}\n",
            "content/build.gradle.kts" to common("api(projects.content.renderData)", "implementation(libs.kubriko.sprites)"),
            "content/render-data/build.gradle.kts" to common("api(libs.kubriko.engine)", "api(project(\":gameplay\"))"),
            "shell/build.gradle.kts" to common("implementation(libs.kubriko.keyboardInput)", "implementation(projects.gameplay)"),
        )

        init {
            File(root, "src").deleteRecursively()
            others.forEach { (path, text) -> File(root, path).apply { parentFile.mkdirs() }.writeText(text) }
            gameplay.apply { parentFile.mkdirs() }.writeText(common("api(libs.kubriko.collision)", "implementation(libs.kubriko.creatorApi)", "implementation(projects.content) // The levels."))
            val entries = listOf("keyboardInput" to "keyboard-input", "sprites" to "sprites").joinToString("\n") { (alias, name) ->
                "kubriko-$alias = { group = \"io.github.pandulapeter.kubriko\", name = \"plugin-$name\", version.ref = \"kubriko\" }"
            }
            catalog.writeText(CATALOG.replace("\n\n[plugins]", "\n$entries\n\n[plugins]"))
            source("gameplay", "Game.kt", "import com.pandulapeter.kubriko.collision.CollisionManager\n")
        }

        fun source(module: String, name: String, text: String) = File(root, "$module/src/commonMain/kotlin/$name").apply { parentFile.mkdirs() }.writeText(text)

        fun sync() = KubrikoBuildFiles(root, "0.9.0", useMavenLocal = false, sourceDirectory = SOURCES).sync()

        private fun common(vararg lines: String) = "kotlin {\n    sourceSets {\n        commonMain.dependencies {\n${lines.joinToString("") { "            $it\n" }}        }\n    }\n}\n"
    }

    @Test
    fun versionsAreComparedByTheirNumbers() {
        assertTrue(KubrikoBuildFiles.compareVersions("0.10.0", "0.9.1") > 0)
        assertTrue(KubrikoBuildFiles.compareVersions("0.8", "0.8.1") < 0)
        assertEquals(0, KubrikoBuildFiles.compareVersions("0.8.1-creator", "0.8.1"))
    }

    @Test
    fun theLibrariesAreFoundByThePackagesTheCodeNames() {
        assertEquals(
            setOf(KubrikoArtifact.ENGINE, KubrikoArtifact.CREATOR_API, KubrikoArtifact.SCENE_EDITOR_API, KubrikoArtifact.SPRITES),
            KubrikoArtifact.usedBy(sequenceOf("import com.pandulapeter.kubriko.sceneEditor.Editable\n// com.pandulapeter.kubriko.sprites.SpriteManager\nimport com.pandulapeter.kubriko.logger.Logger")),
        )
    }

    private companion object {
        const val SOURCES = "gameplay/src/commonMain/kotlin"
        val CATALOG = """
            |[versions]
            |compose-multiplatform = "1.12.1"
            |kotlin = "2.4.21"
            |kubriko = "0.9.0"
            |
            |[libraries]
            |compose-resources = { group = "org.jetbrains.compose.components", name = "components-resources", version.ref = "compose-multiplatform" }
            |kubriko-collision = { group = "io.github.pandulapeter.kubriko", name = "plugin-collision", version.ref = "kubriko" }
            |kubriko-creatorApi = { group = "io.github.pandulapeter.kubriko", name = "tool-creator-api", version.ref = "kubriko" }
            |kubriko-engine = { group = "io.github.pandulapeter.kubriko", name = "engine", version.ref = "kubriko" }
            |
            |[plugins]
            |compose = { id = "org.jetbrains.compose", version.ref = "compose-multiplatform" }
            |
        """.trimMargin()

        val BUILD = """
            |kotlin {
            |    sourceSets {
            |        commonMain.dependencies {
            |            implementation(libs.compose.resources)
            |            implementation(libs.kubriko.collision)
            |            implementation(libs.kubriko.creatorApi)
            |            implementation(libs.kubriko.engine)
            |        }
            |    }
            |}
            |
        """.trimMargin()

        val DESKTOP_BUILD = """
            |kotlin {
            |    sourceSets {
            |        commonMain.dependencies {
            |            api(libs.kubriko.engine)
            |        }
            |        desktopMain.dependencies {
            |            implementation(libs.kubriko.collision)
            |        }
            |    }
            |}
            |
        """.trimMargin()

        val SETTINGS = """
            |rootProject.name = "game"
            |
            |dependencyResolutionManagement {
            |    repositories {
            |        google()
            |        mavenCentral()
            |    }
            |}
            |
        """.trimMargin()
    }
}
