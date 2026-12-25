/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.code

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.ui.text.TextRange
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CodeTabsTest {
    private val tabs = CodeTabs()

    @Test
    fun aFileIsOpenOnceAndClosingItGoesToTheOneNextToIt() {
        listOf("a.kt", "b.kt", "c.kt", "a.kt").forEach(tabs::open)
        assertEquals(listOf("a.kt", "b.kt", "c.kt"), tabs.paths)
        assertEquals("c.kt", tabs.close("b.kt"))
        assertEquals("a.kt", tabs.close("c.kt"))
        assertNull(tabs.close("a.kt"))
        assertNull(tabs.close("a.kt"))
    }

    @Test
    fun aFileKeepsWhatIsTypedIntoItUntilItIsClosed() {
        tabs.open("a.kt")
        assertNull(tabs.stateOf("a.kt"))
        tabs.onRead("a.kt", "one") { _, _, _, _ -> }
        val state = assertNotNull(tabs.stateOf("a.kt"))
        tabs.onRead("a.kt", "two") { _, _, _, _ -> }
        assertEquals("two", state.draft.text.toString())
        assertEquals(state, tabs.stateOf("a.kt"))
        tabs.close("a.kt")
        assertNull(tabs.stateOf("a.kt"))
    }

    @Test
    fun aMovedFileKeepsItsTabWithWhatIsTypedWhichIsSavedWhereItIsNow() {
        val saves = mutableListOf<String>()
        listOf("a.kt", "b.kt", "c.kt").forEach(tabs::open)
        tabs.onRead("b.kt", "one") { path, text, known, _ -> saves += "$path: $known > $text" }
        val state = assertNotNull(tabs.stateOf("b.kt"))
        tabs.focusedPath = "b.kt"
        tabs.move("b.kt", "c.kt")
        assertEquals(listOf("a.kt", "c.kt"), tabs.paths, "A tab of what was there before is that of the moved file.")
        assertEquals(state, tabs.stateOf("c.kt"))
        assertNull(tabs.stateOf("b.kt"))
        assertEquals("c.kt", tabs.focusedPath)
        state.draft.setTextAndPlaceCursorAtEnd("two")
        state.save()
        assertEquals(listOf("c.kt: one > two"), saves)
        tabs.move("gone.kt", "d.kt")
        assertEquals(listOf("a.kt", "c.kt"), tabs.paths)
    }

    @Test
    fun onlyAFileBeingEditedIsFoundIn() {
        tabs.open("a.kt")
        tabs.onRead("a.kt", "one") { _, _, _, _ -> }
        assertFalse(tabs.find())
        tabs.focusedPath = "a.kt"
        assertTrue(tabs.find())
        assertTrue(tabs.stateOf("a.kt")!!.find.isOpen)
    }

    @Test
    fun aTabIsNamedByAsMuchOfItsPathAsTellsItApart() {
        assertEquals(
            mapOf("app/build.gradle.kts" to "app/build.gradle.kts", "build.gradle.kts" to "build.gradle.kts", "src/a/Game.kt" to "a/Game.kt", "src/b/Game.kt" to "b/Game.kt", "src/Menu.kt" to "Menu.kt"),
            shortNamesOf(listOf("app/build.gradle.kts", "build.gradle.kts", "src/a/Game.kt", "src/b/Game.kt", "src/Menu.kt")),
        )
    }

    @Test
    fun matchesAreGoneThroughBothWaysAndAround() {
        val matches = listOf(2..3, 10..11, 20..21)
        assertEquals(listOf(0, 0, 1, 2, 0), listOf(TextRange(0), TextRange(2), TextRange(2, 4), TextRange(15), TextRange(20, 22)).map { matches.nextMatch(it, isBackwards = false) })
        assertEquals(listOf(2, 2, 0), listOf(TextRange(0), TextRange(2, 4), TextRange(10)).map { matches.nextMatch(it, isBackwards = true) })
        assertNull(emptyList<IntRange>().nextMatch(TextRange(0), isBackwards = false))
    }

    @Test
    fun onlyTheLastBuildsProblemsAreToldByFileAndLine() {
        val root = File("game").absoluteFile
        val old = ConsoleEntry.Problem("Old", location = null, path = "src/Game.kt", line = 1)
        val relative = ConsoleEntry.Problem("Unresolved reference", location = null, path = "src/Game.kt", line = 3, column = 7)
        val absolute = ConsoleEntry.Problem("Type mismatch", location = null, path = File(root, "src/Game.kt").path, line = 3)
        val outside = ConsoleEntry.Problem("Elsewhere", location = null, path = File(root.parentFile, "Other.kt").path, line = 1)
        val placeless = ConsoleEntry.Problem("Broken", location = null)
        val lines = ConsoleLines(entries = listOf(old, relative, absolute, outside, placeless), problemCount = 4, firstProblem = relative)
        assertEquals(mapOf("src/Game.kt" to mapOf(3 to listOf(relative, absolute))), lines.problemsByFile(root))
        assertEquals(emptyMap(), lines.copy(problemCount = 0, firstProblem = null).problemsByFile(root))
    }
}
