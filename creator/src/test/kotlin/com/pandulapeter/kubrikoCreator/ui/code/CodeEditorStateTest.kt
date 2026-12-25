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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CodeEditorStateTest {
    private class Save(val text: String, val known: String?, val finish: (Boolean) -> Unit)

    private val saves = mutableListOf<Save>()
    private val state = CodeEditorState("val a = 1\n") { text, known, onResult -> saves += Save(text, known, onResult) }

    private fun type(text: String) = state.draft.setTextAndPlaceCursorAtEnd(text)

    @Test
    fun nothingIsSavedUntilAskedForAndNothingWithoutAChange() {
        var results = emptyList<Boolean>()
        state.save { results += it }
        assertEquals(listOf(true), results)
        type("val a = 2\n")
        assertTrue(state.hasUnsavedText)
        assertEquals(0, saves.size)
        state.save { results += it }
        assertEquals("val a = 2\n" to "val a = 1\n", saves.single().text to saves.single().known)
        assertEquals(1, results.size)
        saves.single().finish(true)
        assertEquals(listOf(true, true), results)
        assertFalse(state.hasUnsavedText)
    }

    @Test
    fun whatIsTypedDuringASaveIsSavedAfterItForWhoeverWaits() {
        type("b")
        state.save()
        type("bc")
        var isSaved: Boolean? = null
        state.save { isSaved = it }
        assertEquals(1, saves.size)
        saves[0].finish(true)
        assertEquals("bc" to "b", saves[1].text to saves[1].known)
        assertNull(isSaved)
        saves[1].finish(true)
        assertEquals(true, isSaved)
    }

    @Test
    fun aFailedSaveKeepsWhatIsTypedAndAsksBeforeLeaving() {
        type("b")
        state.save()
        saves[0].finish(false)
        assertTrue(state.isSaveFailed && state.asksBeforeLeaving)
        state.save()
        saves[1].finish(true)
        assertFalse(state.isSaveFailed || state.asksBeforeLeaving)
    }

    @Test
    fun aChangeElsewhereIsShownAtOnceKeepingTheCaretAndCanBeUndone() {
        state.draft.edit { selection = TextRange(9) }
        state.onRead("// New\nval a = 1\n")
        assertEquals("// New\nval a = 1\n", state.draft.text.toString())
        assertEquals(TextRange(16), state.draft.selection)
        assertFalse(state.hasUnsavedText)
        state.undo()
        assertEquals("val a = 1\n", state.draft.text.toString())
        assertTrue(state.hasUnsavedText)
        state.redo()
        assertFalse(state.hasUnsavedText)
    }

    @Test
    fun aChangeElsewhereWhileSomethingIsTypedIsTheUsersToSettle() {
        type("mine")
        state.onRead("theirs")
        assertEquals("theirs", state.theirs)
        var isSaved: Boolean? = null
        state.save { isSaved = it }
        assertEquals(false, isSaved)
        assertEquals(0, saves.size)
        state.keepMine()
        assertEquals("mine" to "theirs", saves.single().text to saves.single().known)
        saves.single().finish(true)
        assertNull(state.theirs)

        type("mine again")
        state.onRead("theirs again")
        state.loadTheirs()
        assertEquals("theirs again", state.draft.text.toString())
        assertFalse(state.hasUnsavedText)
    }

    @Test
    fun aConflictIsOverOnceTheFileIsAsItWasOrAsTyped() {
        type("mine")
        state.onRead("theirs")
        state.onRead("val a = 1\n")
        assertNull(state.theirs)
        state.onRead("theirs")
        state.onRead("mine")
        assertNull(state.theirs)
        assertFalse(state.hasUnsavedText)
    }

    @Test
    fun readingItsOwnSaveBeforeHearingOfItIsNoConflict() {
        type("b")
        state.save()
        type("bc")
        state.onRead("b")
        assertNull(state.theirs)
        saves[0].finish(true)
        assertTrue(state.hasUnsavedText)
        assertEquals("bc", state.draft.text.toString())
    }

    @Test
    fun aFileThatIsGoneIsOnlyPutBack() {
        type("b")
        state.onGone()
        assertTrue(state.asksBeforeLeaving)
        state.save()
        assertEquals(0, saves.size)
        state.putBack()
        assertEquals("b" to null, saves.single().text to saves.single().known)
        saves.single().finish(true)
        assertFalse(state.isGone || state.hasUnsavedText)
    }

    @Test
    fun goingToALineEndsUpAsNearAsTheTextHasIt() {
        val state = CodeEditorState("one\ntwo\n\nfour") { _, _, _ -> }
        fun caretAt(line: Int, column: Int = 1): Int {
            state.goTo(line, column)
            return state.draft.selection.end
        }
        assertEquals(0, caretAt(1))
        assertEquals(6, caretAt(2, 3))
        assertEquals(7, caretAt(2, 40))
        assertEquals(8, caretAt(3))
        assertEquals(9, caretAt(4))
        assertEquals(9, caretAt(99), "The last line there is")
        assertEquals(0, caretAt(0, 0))
        assertTrue(state.isRevealing)
    }

    @Test
    fun whatIsTypedIsKeptWhileTheFileCantBeEdited() {
        type("mine")
        state.onUneditable()
        assertTrue(state.asksBeforeLeaving)
        var isSaved: Boolean? = null
        state.save { isSaved = it }
        assertEquals(false, isSaved)
        assertEquals(0, saves.size)
        assertEquals("mine", state.draft.text.toString())
        state.onRead("val a = 1\n")
        assertFalse(state.asksBeforeLeaving)
        state.save()
        assertEquals("mine", saves.single().text)
    }
}
