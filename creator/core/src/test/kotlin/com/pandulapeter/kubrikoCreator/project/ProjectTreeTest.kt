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

import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.withoutListing
import com.pandulapeter.kubrikoCreator.testing.withoutSearching
import org.junit.Assume.assumeTrue
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProjectTreeTest {
    private val root = testDirectory()

    private fun write(vararg paths: String) = paths.forEach { File(root, it).apply { parentFile.mkdirs() }.writeText("") }

    private fun walkedFiles(root: File = this.root, skipped: Set<String> = emptySet(), hiddenDirectory: String? = null) =
        ProjectTree.walk(root, skipped, hiddenDirectory).filter { it.isFile }.map { it.relativeTo(root).invariantSeparatorsPath }.sorted().toList()

    @Test
    fun buildAndToolFoldersAreSkippedOutsideSourceFolders() {
        val skippedFolders = listOf("build", "out", "node_modules", "Pods", "DerivedData", "xcuserdata", "worktrees", ".gradle", ".git")
        skippedFolders.forEach { write("$it/File.kt", "app/$it/File.kt") }
        write("app/src/commonMain/kotlin/Game.kt")
        assertEquals(listOf("app/src/commonMain/kotlin/Game.kt"), walkedFiles())
    }

    @Test
    fun foldersInsideSourceFoldersMayHaveAnyName() {
        write("src/commonMain/kotlin/com/game/build/Level.kt", "src/commonMain/composeResources/files/scenes/out/level.json", "app/src/main/node_modules/Tool.kt")
        assertEquals(
            listOf("app/src/main/node_modules/Tool.kt", "src/commonMain/composeResources/files/scenes/out/level.json", "src/commonMain/kotlin/com/game/build/Level.kt"),
            walkedFiles(),
        )
    }

    @Test
    fun skippedFoldersAreSkippedInsideSourceFoldersToo() {
        write(".kubriko/project.json", "src/commonMain/kotlin/game/generated/Ball.kt", "src/commonMain/kotlin/game/Game.kt")
        assertEquals(listOf("src/commonMain/kotlin/game/Game.kt"), walkedFiles(skipped = setOf(".kubriko", "generated")))
    }

    @Test
    fun theHiddenFolderIsSkipped() {
        write("src/commonMain/kotlin/game/generated/Ball.kt", "src/commonMain/kotlin/other/generated/Kept.kt")
        assertEquals(listOf("src/commonMain/kotlin/other/generated/Kept.kt"), walkedFiles(hiddenDirectory = "src/commonMain/kotlin/game/generated"))
    }

    @Test
    fun aProjectRootNamedBuildIsWalked() {
        val buildRoot = File(root, "build")
        File(buildRoot, "src/Game.kt").apply { parentFile.mkdirs() }.writeText("")
        assertEquals(listOf("src/Game.kt"), walkedFiles(root = buildRoot))
    }

    @Test
    fun theWalkWithStampsReachesTheSameFilesWithTheStampsReadOneByOne() {
        write(
            "README.md", "build/out.txt", "app/out/Out.kt", "app/src/commonMain/kotlin/game/build/Level.kt", "app/src/commonMain/kotlin/game/generated/Ball.kt",
            "src/commonMain/kotlin/game/generated/Ball.kt", "src/src/build/Deep.kt", "docs/notes/Péter.md", "docs/build/skipped.md", ".kubriko/actors/toys/Ball.json", ".git/HEAD",
        )
        File(root, "README.md").setLastModified(1_700_000_000_123)
        val hidden = "src/commonMain/kotlin/game/generated"
        val stamps = HashMap<String, FileStamp>()
        ProjectTree.walkWithStamps(root, hiddenDirectory = hidden) { path, stamp -> stamps[path] = stamp }
        assertEquals(walkedFiles(hiddenDirectory = hidden).toSet(), stamps.keys)
        assertEquals(setOf("README.md", "app/src/commonMain/kotlin/game/build/Level.kt", "app/src/commonMain/kotlin/game/generated/Ball.kt", "src/src/build/Deep.kt", "docs/notes/Péter.md", ".kubriko/actors/toys/Ball.json"), stamps.keys)
        assertEquals(stamps.mapValues { (path, _) -> FileStamp.of(File(root, path)) }, stamps)
    }

    @Test
    fun linkedFilesAndFoldersAreWalkedButNotALinkBackToAFolderItIsIn() {
        write("shared/notes/a.md", "docs/b.md")
        assumeTrue(
            runCatching {
                Files.createSymbolicLink(File(root, "docs/linked").toPath(), File(root, "shared/notes").toPath())
                Files.createSymbolicLink(File(root, "docs/linked.md").toPath(), File(root, "docs/b.md").toPath())
                Files.createSymbolicLink(File(root, "docs/around").toPath(), root.toPath())
                Files.createSymbolicLink(File(root, "docs/broken.md").toPath(), File(root, "missing.md").toPath())
            }.isSuccess,
        )
        val stamps = HashMap<String, FileStamp>()
        ProjectTree.walkWithStamps(root, onUnread = { _, exception -> throw exception }) { path, stamp -> stamps[path] = stamp }
        assertEquals(setOf("shared/notes/a.md", "docs/b.md", "docs/linked/a.md", "docs/linked.md"), stamps.keys)
        assertEquals(FileStamp.of(File(root, "docs/b.md")), stamps["docs/linked.md"])
    }

    @Test
    fun aFolderThatCannotBeListedIsToldUnlessTheWalkSkipsItAnyway() {
        write("notes/a.md", ".git/HEAD", "b.md")
        val told = mutableListOf<String>()
        fun walked() = buildSet { ProjectTree.walkWithStamps(root, onUnread = { path, _ -> told += path }) { path, _ -> add(path) } }
        withoutListing(File(root, ".git")) { assertEquals(setOf("notes/a.md", "b.md"), walked()) }
        assertEquals(emptyList(), told)
        withoutListing(File(root, "notes")) { assertEquals(setOf("b.md"), walked()) }
        assertEquals(listOf("notes"), told)
        told.clear()
        withoutSearching(File(root, "notes"), "a.md") { assertEquals(setOf("b.md"), walked()) }
        assertEquals(listOf("notes/a.md"), told)
    }

    @Test
    fun onlyWhatIsBelowASourceFolderIsWithinSources() {
        assertTrue(ProjectTree.isWithinSources(root, File(root, "app/src/main/kotlin/Game.kt")))
        assertFalse(ProjectTree.isWithinSources(root, File(root, "app/src")))
        assertFalse(ProjectTree.isWithinSources(File(root, "src"), File(root, "src/build")))
    }
}
