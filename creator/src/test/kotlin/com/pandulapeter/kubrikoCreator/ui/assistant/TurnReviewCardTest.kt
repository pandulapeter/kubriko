/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.assistant

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.ai.assistant.TranscriptItem
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TurnReviewCardTest {
    @Test
    fun keepAndUndoAreOffered() = uiTest {
        val choices = mutableListOf<String>()
        showing { TurnReviewCard(review = TranscriptItem.TurnReview(3), onKeep = { choices += "keep" }, onUndo = { choices += "undo" }) }
        saveSnapshot("turn-review-offered")
        onNodeWithText("Undo").performClick()
        onNodeWithText("Keep").performClick()
        assertEquals(listOf("undo", "keep"), choices)
    }

    @Test
    fun undoWaitsForTheRunningTurn() = uiTest {
        val choices = mutableListOf<String>()
        showing { TurnReviewCard(review = TranscriptItem.TurnReview(3), isBusy = true, onKeep = { choices += "keep" }, onUndo = { choices += "undo" }) }
        onNodeWithText("Undo").assertIsNotEnabled().performClick()
        onNodeWithText("Keep").performClick()
        assertEquals(listOf("keep"), choices)
    }

    @Test
    fun aPartlyUndoneTurnOffersItsRest() = uiTest {
        var undos = 0
        showing { TurnReviewCard(review = TranscriptItem.TurnReview(3, TranscriptItem.TurnReview.State.PARTLY_UNDONE), onKeep = {}, onUndo = { undos++ }) }
        onNodeWithText("Undone, except what was changed again since.", substring = true).assertExists()
        onNodeWithText("Keep").assertDoesNotExist()
        saveSnapshot("turn-review-partly-undone")
        onNodeWithText("Undo the rest").performClick()
        assertEquals(1, undos)
    }

    @Test
    fun aTurnThatCouldNotBeUndoneYetSaysWhyAndIsStillOffered() = uiTest {
        val choices = mutableListOf<String>()
        showing { TurnReviewCard(review = TranscriptItem.TurnReview(3, TranscriptItem.TurnReview.State.WAITING_FOR_WRITES), onKeep = { choices += "keep" }, onUndo = { choices += "undo" }) }
        onNodeWithText("a later change couldn't be saved", substring = true).assertExists()
        saveSnapshot("turn-review-waiting-for-writes")
        onNodeWithText("Undo").performClick()
        onNodeWithText("Keep").performClick()
        assertEquals(listOf("undo", "keep"), choices)
    }

    @Test
    fun aTurnThatCanNoLongerBeUndoneSaysSo() = uiTest {
        showing { TurnReviewCard(review = TranscriptItem.TurnReview(3, TranscriptItem.TurnReview.State.NOT_UNDONE), onKeep = {}, onUndo = {}) }
        onNodeWithText("These changes can no longer be undone.").assertExists()
        onNodeWithText("Undo").assertDoesNotExist()
        saveSnapshot("turn-review-not-undone")
    }
}
