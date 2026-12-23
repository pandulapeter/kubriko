/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.screenplay

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PageEditorStateTest {
    private val page = "# The hero\n\nA knight.\n\n## Moves\n\nRuns.\n"
    private val saved = mutableListOf<String>()
    private val state = PageEditorState(page, savingTo(saved))

    @Test
    fun anImageGoesIntoTheSectionOfTheChunkTypedInto() {
        assertNull(state.currentSection())
        state.edit(1)
        assertNull(state.currentSection())
        state.edit(3)
        assertEquals("Moves", state.currentSection())
        state.finish()
        assertNull(state.currentSection())
    }

    @Test
    fun aChunkIsTypedIntoInItsFrameAndSavedWhole() {
        state.edit(1)
        assertEquals("A knight.", state.session?.draft?.text?.toString())
        state.session!!.draft.setTextAndPlaceCursorAtEnd("A knight.\n\nWho jumps.")
        state.save()
        assertEquals(listOf("# The hero\n\nA knight.\n\nWho jumps.\n\n## Moves\n\nRuns.\n"), saved)
        state.onPageChanged(saved.last())
        assertEquals("A knight.\n\nWho jumps.", state.session?.draft?.text?.toString())
    }

    @Test
    fun goingToAChunkAfterTheOneTypedIntoFindsItInTheSavedPage() {
        state.edit(1)
        state.session!!.draft.setTextAndPlaceCursorAtEnd("A knight.\n\nWho jumps.")
        state.edit(state.indexOf(1, isAfter = true))
        assertEquals("Runs.", state.session?.draft?.text?.toString())
        assertEquals(1, saved.size)
    }

    @Test
    fun anEarlierSaveComingBackLateKeepsTyping() {
        state.edit(1)
        state.session!!.draft.setTextAndPlaceCursorAtEnd("A knight.\n\nWho")
        state.save()
        state.session!!.draft.setTextAndPlaceCursorAtEnd("A knight.\n\nWho jumps.")
        state.save()
        state.onPageChanged(saved.first())
        state.onPageChanged(saved.last())
        assertEquals("A knight.\n\nWho jumps.", state.session?.draft?.text?.toString())
        assertEquals(saved.last(), state.text)
    }

    @Test
    fun changesElsewhereAboveAndBelowKeepWhatIsTypedInItsPlace() {
        type(1, "A knight who jumps.")
        state.onPageChanged("# The heroine\n\nNew first.\n\nA knight.\n\n## Moves\n\nRuns and hides.\n")
        assertEquals("A knight who jumps.", state.session?.draft?.text?.toString())
        assertFalse(state.session!!.isConflicting)
        state.finish()
        assertEquals(listOf("# The heroine\n\nNew first.\n\nA knight who jumps.\n\n## Moves\n\nRuns and hides.\n"), saved)
    }

    @Test
    fun aChangeElsewhereWithWindowsLineBreaksKeepsWhatIsTyped() {
        type(1, "A knight who jumps.")
        state.onPageChanged(page.replace("Runs.", "Hides.").replace("\n", "\r\n"))
        state.finish()
        assertEquals(listOf("# The hero\n\nA knight who jumps.\n\n## Moves\n\nHides.\n"), saved)
    }

    @Test
    fun aChunkLikeAnotherIsStillTheOneTypedInto() {
        val twins = PageEditorState("Same.\n\nMiddle.\n\nSame.\n", savingTo(saved))
        twins.edit(2)
        twins.session!!.draft.setTextAndPlaceCursorAtEnd("Mine.")
        twins.onPageChanged("Added.\n\nSame.\n\nMiddle.\n\nSame.\n")
        twins.finish()
        assertEquals(listOf("Added.\n\nSame.\n\nMiddle.\n\nMine.\n"), saved)
    }

    @Test
    fun aNewChunkStaysAtTheEndOfAPageChangedElsewhere() {
        state.append()
        state.session!!.draft.setTextAndPlaceCursorAtEnd("## Planned")
        state.onPageChanged("# The hero\n\nAdded.\n")
        state.finish()
        assertEquals(listOf("# The hero\n\nAdded.\n\n## Planned\n"), saved)
    }

    @Test
    fun aClearedChunkTypedAnewGoesBackToItsPlace() {
        type(1, "")
        state.save()
        assertEquals("# The hero\n\n## Moves\n\nRuns.\n", saved.last())
        state.onPageChanged(saved.last())
        state.onPageChanged("# The hero\n\n## Moves\n\nHides.\n")
        state.session!!.draft.setTextAndPlaceCursorAtEnd("A squire.")
        state.finish()
        assertEquals("# The hero\n\nA squire.\n\n## Moves\n\nHides.\n", saved.last())
    }

    @Test
    fun aChangeElsewhereToTheChunkIsFollowedWhenNothingTypedIsUnsaved() {
        state.edit(1)
        state.onPageChanged(page.replace("A knight.", "A squire."))
        assertEquals("A squire.", state.session?.draft?.text?.toString())
        assertFalse(state.session!!.isConflicting)
        state.onPageChanged("# The hero\n\n## Moves\n\nRuns.\n")
        assertNull(state.session)
        assertEquals(emptyList(), saved)
    }

    @Test
    fun aChangeElsewhereToTheChunkTypedIntoWaitsForTheUserToKeepTheirs() {
        type(1, "A knight who jumps.")
        state.onPageChanged(page.replace("A knight.", "A squire."))
        assertTrue(state.session!!.isConflicting)
        assertEquals("A squire.", state.session?.saved)
        state.save()
        assertEquals(emptyList(), saved)
        state.keepMine()
        assertEquals(listOf(page.replace("A knight.", "A knight who jumps.")), saved)
        assertFalse(state.session!!.isConflicting)
    }

    @Test
    fun theChangeElsewhereLoadedIsTypedOnIn() {
        type(1, "A knight who jumps.")
        state.onPageChanged(page.replace("A knight.", "A squire."))
        state.loadTheirs()
        assertEquals("A squire.", state.session?.draft?.text?.toString())
        state.finish()
        assertEquals(emptyList(), saved)
    }

    @Test
    fun aConflictLeftWithoutChoosingKeepsBoth() {
        type(1, "A knight who jumps.")
        state.onPageChanged(page.replace("A knight.", "A squire."))
        state.edit(state.indexOf(1, isAfter = true))
        assertEquals("Runs.", state.session?.draft?.text?.toString())
        assertEquals(listOf(page.replace("A knight.", "A squire.\n\nA knight who jumps.")), saved)
    }

    @Test
    fun aChunkDeletedElsewhereWhileTypedIntoCanBeKept() {
        type(1, "A knight who jumps.")
        state.onPageChanged("# The hero\n\n## Moves\n\nRuns.\n")
        assertTrue(state.session!!.isConflicting)
        assertEquals("", state.session?.saved)
        state.keepMine()
        assertEquals(listOf(page.replace("A knight.", "A knight who jumps.")), saved)
    }

    @Test
    fun aSaveWrittenOverElsewhereIsAConflictUntilItComesBack() {
        type(1, "A knight who jumps.")
        state.save()
        state.onPageChanged(page.replace("Runs.", "Hides."))
        assertTrue(state.session!!.isConflicting)
        state.onPageChanged(saved.single())
        assertFalse(state.session!!.isConflicting)
        assertEquals("A knight who jumps.", state.session?.draft?.text?.toString())
    }

    private fun type(index: Int, text: String) = state.type(index, text)

    @Test
    fun aNewChunkIsAddedAtTheEndOnlyIfSomethingWasTyped() {
        state.append()
        state.finish()
        assertEquals(emptyList(), saved)
        state.append()
        state.session!!.draft.setTextAndPlaceCursorAtEnd("## Planned")
        state.finish()
        assertEquals(page.trimEnd('\n') + "\n\n## Planned\n", saved.single())
    }

    @Test
    fun aPageWithWindowsLineBreaksIsntWrittenWhenNothingWasTyped() {
        val windows = PageEditorState(page.replace("\n", "\r\n"), savingTo(saved))
        windows.edit(1)
        windows.save()
        windows.onPageChanged(page.replace("\n", "\r\n"))
        assertEquals(emptyList(), saved)
        assertEquals("A knight.", windows.session?.draft?.text?.toString())
    }

    @Test
    fun aNewChunkSavedOnceIsRemovedWhenItIsCleared() {
        state.append()
        state.session!!.draft.setTextAndPlaceCursorAtEnd("Hello")
        state.save()
        state.session!!.draft.setTextAndPlaceCursorAtEnd("")
        state.finish()
        assertEquals(page, saved.last())
    }

    /**
     * Saves on their way, each told how it went by the test.
     */
    private val results = mutableListOf<(Boolean) -> Unit>()

    private fun slowState() = PageEditorState(page) { text, onResult ->
        saved += text
        results += onResult
    }

    private fun PageEditorState.type(index: Int, text: String) {
        edit(index)
        session!!.draft.setTextAndPlaceCursorAtEnd(text)
    }

    @Test
    fun keepingMineLeavesAChunkNextToItThatChangedToo() {
        val state = PageEditorState("# H\n\nA\n\nB\n\n## M\n", savingTo(saved))
        state.type(2, "B mine")
        state.onPageChanged("# H\n\nA2\n\nB2\n\n## M\n")
        assertEquals("B2", state.session?.saved)
        state.keepMine()
        assertEquals(listOf("# H\n\nA2\n\nB mine\n\n## M\n"), saved)
    }

    @Test
    fun aConflictEndsOnceTheChunkIsAsItWasAgain() {
        type(1, "A knight who jumps.")
        state.onPageChanged(page.replace("A knight.", "A squire."))
        state.onPageChanged(page.replace("Runs.", "Hides."))
        assertFalse(state.session!!.isConflicting)
        state.finish()
        assertEquals(listOf(page.replace("A knight.", "A knight who jumps.").replace("Runs.", "Hides.")), saved)
    }

    @Test
    fun aConflictOverADeletedChunkEndsOnceItIsBack() {
        type(1, "A knight who jumps.")
        state.onPageChanged("# The hero\n\n## Moves\n\nRuns.\n")
        assertTrue(state.session!!.isConflicting)
        state.onPageChanged(page)
        assertFalse(state.session!!.isConflicting)
        state.finish()
        assertEquals(listOf(page.replace("A knight.", "A knight who jumps.")), saved)
    }

    @Test
    fun aDeletedChunkThatComesBackChangedIsStillAConflictWithIt() {
        type(1, "A knight who jumps.")
        state.onPageChanged("# The hero\n\n## Moves\n\nRuns.\n")
        state.onPageChanged(page.replace("A knight.", "A knight, old."))
        assertEquals("A knight, old.", state.session?.saved)
        state.keepMine()
        assertEquals(listOf(page.replace("A knight.", "A knight who jumps.")), saved)
    }

    @Test
    fun aFailedSaveIsTriedAgainAsItIsAndThePageElsewhereIsFollowedMeanwhile() {
        val state = slowState()
        state.type(1, "A knight who jumps.")
        state.save()
        results.last()(false)
        assertTrue(state.isSaveFailed && state.asksBeforeLeaving)
        assertEquals("A knight.", state.session?.saved)
        state.onPageChanged(page.replace("Runs.", "Hides."))
        assertFalse(state.session!!.isConflicting)
        state.tryAgain()
        val merged = page.replace("A knight.", "A knight who jumps.").replace("Runs.", "Hides.")
        assertEquals(merged, saved.last())
        results.last()(true)
        assertFalse(state.isSaveFailed)
        state.onPageChanged(merged)
        assertEquals("A knight who jumps.", state.session?.draft?.text?.toString())
    }

    @Test
    fun aSaveThatFailsAfterItsChunkWasLeftStaysOnThePageAndGoesWithTheNext() {
        val state = slowState()
        state.type(1, "A knight who jumps.")
        state.edit(3)
        results.single()(false)
        assertEquals("Runs.", state.session?.draft?.text?.toString())
        state.onPageChanged("# The heroine\n\nA knight.\n\n## Moves\n\nRuns.\n")
        state.session!!.draft.setTextAndPlaceCursorAtEnd("Hides.")
        state.finish()
        assertEquals("# The heroine\n\nA knight who jumps.\n\n## Moves\n\nHides.\n", saved.last())
    }

    @Test
    fun aNewChunkWhoseSaveFailedIsStillNew() {
        val state = slowState()
        state.append()
        state.session!!.draft.setTextAndPlaceCursorAtEnd("Hello")
        state.save()
        results.single()(false)
        state.session!!.draft.setTextAndPlaceCursorAtEnd("")
        state.finish()
        assertEquals(page, state.text)
        assertEquals(1, saved.size)
        assertFalse(state.asksBeforeLeaving)
    }

    @Test
    fun whenTwoSavesInARowFailBothAreTriedAgain() {
        val state = slowState()
        state.type(1, "A knight who")
        state.save()
        state.session!!.draft.setTextAndPlaceCursorAtEnd("A knight who jumps.")
        state.save()
        results[0](false)
        assertFalse(state.isSaveFailed, "the second save holds the first one's text")
        results[1](false)
        assertTrue(state.isSaveFailed)
        assertEquals("A knight.", state.session?.saved)
        state.finish()
        assertEquals(page.replace("A knight.", "A knight who jumps."), saved.last())
        assertEquals(3, saved.size)
    }

    @Test
    fun aSaveRefusedAtOnceWhileTheChunkIsLeftLosesNothing() {
        val state = PageEditorState(page) { _, onResult -> onResult(false) }
        state.type(1, "A knight who jumps.")
        state.finish()
        assertEquals(page.replace("A knight.", "A knight who jumps."), state.text)
        assertTrue(state.asksBeforeLeaving)
        state.discard()
        assertEquals(page, state.text)
        assertFalse(state.asksBeforeLeaving)
    }

    @Test
    fun leavingWaitsForTheSaveAndIsToldHowItWent() {
        val state = slowState()
        val events = mutableListOf<String>()
        fun leave() = state.leave(onSaved = { events += "saved" }, onNotSaved = { events += "not saved" })
        state.type(1, "A knight who jumps.")
        leave()
        assertEquals(emptyList(), events)
        results.last()(false)
        assertEquals(listOf("not saved"), events)
        leave()
        results.last()(true)
        assertEquals(listOf("not saved", "saved"), events)
        leave()
        assertEquals(3, events.size, "with nothing to save, leaving doesn't wait")
        assertEquals(2, saved.size)
    }

    @Test
    fun leavingAConflictSavesBothFirst() {
        val state = slowState()
        var hasLeft = false
        state.type(1, "A knight who jumps.")
        state.onPageChanged(page.replace("A knight.", "A squire."))
        state.leave(onSaved = { hasLeft = true }, onNotSaved = {})
        assertEquals(listOf(page.replace("A knight.", "A squire.\n\nA knight who jumps.")), saved)
        assertFalse(hasLeft)
        results.single()(true)
        assertTrue(hasLeft)
    }

    @Test
    fun aPageThatIsGoneIsSavedOnlyOnceItIsBack() {
        type(1, "A knight who jumps.")
        state.isGone = true
        state.save()
        state.finish()
        assertEquals(emptyList(), saved)
        assertTrue(state.asksBeforeLeaving)
        state.isGone = false
        state.onPageChanged(page)
        state.tryAgain()
        assertEquals(listOf(page.replace("A knight.", "A knight who jumps.")), saved)
        assertFalse(state.asksBeforeLeaving)
    }

    @Test
    fun aPageThatIsGoneWithNothingTypedAsksNothing() {
        state.edit(1)
        state.isGone = true
        assertFalse(state.asksBeforeLeaving)
        state.finish()
        assertFalse(state.asksBeforeLeaving)
    }
}
