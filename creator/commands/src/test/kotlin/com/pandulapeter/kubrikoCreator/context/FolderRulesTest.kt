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

import com.pandulapeter.kubrikoCreator.testing.testDirectory
import org.junit.Assume.assumeNoException
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FolderRulesTest {
    private val root = testDirectory()

    private fun write(path: String, text: String = "Be tidy.") = File(root, path).apply { parentFile.mkdirs() }.writeText(text)

    @Test
    fun aProjectWithNoneSaysNothing() {
        write("AGENTS.md")
        write("CLAUDE.md", "@AGENTS.md\n")
        write("ui/CLAUDE.md", "\n")
        assertNull(FolderRules.listed(root), "The root's notes are told in full, and an empty file says nothing.")
        assertEquals(emptyList(), FolderRules.above(root, listOf("ui/src/Menu.kt")))
    }

    @Test
    fun thoseAFolderHasAreListedButNotThoseOfWhatWasBuilt() {
        write("CLAUDE.md")
        write("ui/CLAUDE.md")
        write("ui/build/CLAUDE.md")
        write("ui/src/main/kotlin/AGENTS.md")
        assertEquals(listOf("CLAUDE.md", "ui/CLAUDE.md", "ui/src/main/kotlin/AGENTS.md"), FolderRules.listed(root)!!.lines().drop(1))
    }

    @Test
    fun aVeryLongListIsCutShort() {
        repeat(103) { write("module${1000 + it}/CLAUDE.md") }
        val lines = FolderRules.listed(root)!!.lines()
        assertEquals(102, lines.size)
        assertContains(lines.last(), "3 more")
    }

    @Test
    fun aFileIsUnderThoseOfEveryFolderItIsIn() {
        listOf("CLAUDE.md", "AGENTS.md", "ui/CLAUDE.md", "ui/menu/AGENTS.md", "uiKit/CLAUDE.md", "gameplay/CLAUDE.md").forEach(::write)
        assertEquals(listOf("CLAUDE.md", "ui/CLAUDE.md", "ui/menu/AGENTS.md"), FolderRules.above(root, listOf("ui/menu/Menu.kt", "ui/Theme.kt")))
        assertEquals(listOf("CLAUDE.md"), FolderRules.above(root, listOf("Notes.kt")))
        assertEquals(listOf("CLAUDE.md"), FolderRules.above(root, listOf("ui/Theme.kt", "ui/CLAUDE.md")), "Those the agent works on itself are known to it.")
    }

    @Test
    fun aSecondNameOfAFileIsNoOtherRules() {
        write("AGENTS.md")
        write("ui/AGENTS.md")
        try {
            listOf("CLAUDE.md", "ui/CLAUDE.md").forEach { Files.createSymbolicLink(File(root, it).toPath(), Path.of("AGENTS.md")) }
        } catch (exception: IOException) {
            assumeNoException(exception)
        }
        assertEquals(listOf("ui/CLAUDE.md"), FolderRules.listed(root)!!.lines().drop(1), "Every conversation starts with the root's.")
        assertEquals(listOf("ui/CLAUDE.md"), FolderRules.above(root, listOf("ui/Menu.kt")))
        assertEquals(emptyList(), FolderRules.above(root, listOf("ui/Menu.kt"), known = listOf("ui/AGENTS.md")))
    }

    @Test
    fun anAgentReadingEveryClaudeFileIsToldOfWhatNoneOfThemLeadsTo() {
        write("CLAUDE.md")
        write("renderer/AGENTS.md")
        write("ui/AGENTS.md")
        write("ui/CLAUDE.md", "@AGENTS.md\n\nNo shadows.")
        write("audio/AGENTS.md")
        write("audio/CLAUDE.md", "Quietly.")
        assertEquals(listOf("audio/AGENTS.md", "renderer/AGENTS.md"), FolderRules.listed(root, readsClaudeFiles = true)!!.lines().drop(1))
        assertEquals(listOf("renderer/AGENTS.md"), FolderRules.above(root, listOf("renderer/Water.kt", "ui/Menu.kt"), readsClaudeFiles = true))
    }

    @Test
    fun theCheckoutsOfOtherBranchesHaveNoneForThisOne() {
        write("ui/CLAUDE.md")
        write(".claude/worktrees/water/ui/CLAUDE.md")
        assertEquals(listOf("ui/CLAUDE.md"), FolderRules.listed(root)!!.lines().drop(1))
    }
}
