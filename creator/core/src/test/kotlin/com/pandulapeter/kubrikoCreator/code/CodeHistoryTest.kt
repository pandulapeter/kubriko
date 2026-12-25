/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.code

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CodeHistoryTest {
    private val history = CodeHistory()
    private var text = ""

    private fun become(after: String, caret: Int = text.length) {
        history.onChanged(text, caret, caret, after)
        text = after
    }

    private fun undo() = history.undo()?.also { text = it.applyTo(text) }

    private fun redo() = history.redo()?.also { text = it.applyTo(text) }

    @Test
    fun whatIsTypedInOneGoIsOneStepALine() {
        listOf("v", "va", "val", "val\n", "val\na", "val\nab").forEach { become(it) }
        undo()
        assertEquals("val\n", text)
        undo()
        assertEquals("val", text)
        undo()
        assertEquals("", text)
        assertNull(undo())
        repeat(3) { redo() }
        assertEquals("val\nab", text)
        assertNull(redo())
    }

    @Test
    fun deletingBothWaysIsOneStepEach() {
        become("abcdef")
        become("abcde")
        become("abcd")
        undo()
        assertEquals("abcdef", text)
        become("bcdef")
        become("cdef")
        undo()
        assertEquals("abcdef", text)
    }

    @Test
    fun typingElsewhereOrAfterAStepEndedIsAnotherStep() {
        become("a")
        become("ab")
        become("xab", caret = 0)
        assertEquals(CodeChange(0, 1, "", 0), undo())
        assertEquals("ab", text)
        history.endStep()
        become("abc")
        undo()
        assertEquals("ab", text)
    }

    @Test
    fun aNewChangeForgetsWhatWasUndone() {
        become("a")
        undo()
        become("b")
        assertNull(redo())
        assertEquals("b", text)
    }

    @Test
    fun undoingSelectsWhatWasSelectedAgain() {
        history.onChanged("val speed = 1", 4, 9, "val x = 1")
        assertEquals(CodeChange(4, 5, "speed", 4, 9), history.undo())
        assertEquals(CodeChange(4, 9, "x", 5), history.redo())
    }

    @Test
    fun theShortestChangeIsFoundWhateverRepeats() {
        listOf("" to "a", "aaa" to "aa", "aa" to "aaa", "abc" to "abc", "abab" to "ab", "foo(bar)" to "foo(baz, bar)").forEach { (before, after) ->
            assertEquals(after, CodeChange.between(before, after)?.applyTo(before) ?: before, "$before to $after")
        }
        assertNull(CodeChange.between("same", "same"))
    }
}
