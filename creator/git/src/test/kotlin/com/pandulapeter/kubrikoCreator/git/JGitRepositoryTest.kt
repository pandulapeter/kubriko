/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.git

import com.pandulapeter.kubrikoCreator.foundation.moveWithoutReplacing
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.lib.Constants
import org.eclipse.jgit.treewalk.TreeWalk
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class JGitRepositoryTest {
    private val root = createTempDirectory().toFile()

    private fun write(path: String, text: String) = File(root, path).apply { parentFile.mkdirs(); writeText(text) }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun aFolderWithoutARepositoryHasNone() {
        assertNull(JGitRepository.open(root))
    }

    @Test
    fun aCreatedRepositoryStartsOnMainWithEverythingCommitted() {
        write("README.md", "Hello")
        write("build/out.txt", "ignored")
        write(".gitignore", "build/\n")
        val repository = JGitRepository.create(root, "Created with Kubriko Creator.")
        assertNotNull(JGitRepository.open(root))
        assertEquals(RepositoryStatus(branch = "main", changes = emptyList()), repository.status())
        assertEquals(listOf("Created with Kubriko Creator."), repository.history(10).map { it.message })
    }

    @Test
    fun aCaseOnlyRenameLeavesOnlyTheNewNameInTheCommit() {
        write("notes/plan.txt", "a")
        val repository = JGitRepository.create(root, "First")
        assertTrue(File(root, "notes/plan.txt").moveWithoutReplacing(File(root, "notes/PLAN.txt")))
        repository.commitAll("Renamed")
        val committed = Git.open(root).use { git ->
            TreeWalk(git.repository).use { walk ->
                walk.addTree(git.repository.parseCommit(git.repository.resolve(Constants.HEAD)).tree)
                walk.isRecursive = true
                buildList { while (walk.next()) add(walk.pathString) }
            }
        }
        assertEquals(listOf("notes/PLAN.txt"), committed)
        assertEquals(listOf("notes"), root.list().orEmpty().filter { it != ".git" })
        assertEquals(listOf("PLAN.txt"), File(root, "notes").list().orEmpty().toList())
    }

    @Test
    fun newChangedAndDeletedFilesAreListed() {
        write("kept.txt", "a")
        write("changed.txt", "a")
        write("deleted.txt", "a")
        val repository = JGitRepository.create(root, "First")
        write("changed.txt", "b")
        File(root, "deleted.txt").delete()
        write("new/file.txt", "c")
        assertEquals(
            listOf(
                FileChange("changed.txt", ChangeKind.MODIFIED),
                FileChange("deleted.txt", ChangeKind.DELETED),
                FileChange("new/file.txt", ChangeKind.ADDED),
            ),
            repository.status().changes,
        )
    }

    @Test
    fun committingRecordsEveryKindOfChange() {
        write("changed.txt", "a")
        write("deleted.txt", "a")
        val repository = JGitRepository.create(root, "First")
        write("changed.txt", "b")
        File(root, "deleted.txt").delete()
        write("new.txt", "c")
        repository.commitAll("Second")
        assertTrue(repository.status().changes.isEmpty())
        val history = repository.history(10)
        assertEquals(listOf("Second", "First"), history.map { it.message })
        assertEquals(7, history.first().id.length)
        assertTrue(history.first().time >= history.last().time)
    }

    @Test
    fun theHistoryIsLimitedToTheMostRecentCommits() {
        write("file.txt", "0")
        val repository = JGitRepository.create(root, "Commit 0")
        (1..5).forEach {
            write("file.txt", "$it")
            repository.commitAll("Commit $it")
        }
        assertEquals(listOf("Commit 5", "Commit 4"), repository.history(2).map { it.message })
    }

    @Test
    fun discardingRestoresChangedAndDeletedFilesAndRemovesNewOnes() {
        write("changed.txt", "original")
        write("deleted.txt", "original")
        val repository = JGitRepository.create(root, "First")
        write("changed.txt", "edited")
        File(root, "deleted.txt").delete()
        write("new.txt", "new")
        write("kept.txt", "keep me")
        repository.discard(listOf("changed.txt", "deleted.txt", "new.txt"))
        assertEquals("original", File(root, "changed.txt").readText())
        assertEquals("original", File(root, "deleted.txt").readText())
        assertFalse(File(root, "new.txt").exists())
        assertEquals(listOf(FileChange("kept.txt", ChangeKind.ADDED)), repository.status().changes)
    }

    @Test
    fun discardingAFileThatWasAddedToTheIndexRemovesItToo() {
        write("first.txt", "a")
        val repository = JGitRepository.create(root, "First")
        write("staged.txt", "b")
        org.eclipse.jgit.api.Git.open(root).use { it.add().addFilepattern("staged.txt").call() }
        repository.discard(listOf("staged.txt"))
        assertFalse(File(root, "staged.txt").exists())
        assertTrue(repository.status().changes.isEmpty())
    }

    @Test
    fun discardingInARepositoryWithoutACommitRemovesStagedAndNewFiles() {
        org.eclipse.jgit.api.Git.init().setDirectory(root).setInitialBranch("main").call().use { git ->
            write("staged.txt", "a")
            write("kept.txt", "b")
            git.add().addFilepattern(".").call()
        }
        write("new.txt", "c")
        val repository = assertNotNull(JGitRepository.open(root))
        repository.discard(listOf("staged.txt", "new.txt"))
        assertFalse(File(root, "staged.txt").exists())
        assertFalse(File(root, "new.txt").exists())
        assertEquals(listOf(FileChange("kept.txt", ChangeKind.ADDED)), repository.status().changes)
    }
}
