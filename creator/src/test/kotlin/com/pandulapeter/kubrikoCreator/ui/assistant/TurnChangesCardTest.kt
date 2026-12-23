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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.ai.assistant.TranscriptItem
import com.pandulapeter.kubrikoCreator.commands.ChangeRecord
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.LocalPlaceOpening
import com.pandulapeter.kubrikoCreator.ui.PlaceOpening
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TurnChangesCardTest {
    private val changes = TranscriptItem.TurnChanges(
        sinceRevision = 3,
        changes = listOf(
            ChangeRecord(4, "add_block", CommandTarget.BlockType("Ball", 0, 1)),
            ChangeRecord(5, "set_appearance", CommandTarget.BlockType("Paddle")),
        ),
    )

    @Test
    fun whatATurnChangedIsListedWithoutKeepAndUndo() = uiTest {
        showing { TurnChangesCard(changes = changes) }
        onNodeWithText("What changed").assertExists()
        onNodeWithText(" · Paddle", substring = true).assertExists()
        onNodeWithText("Keep").assertDoesNotExist()
        saveSnapshot("turn-changes")
    }

    private fun changesOf(count: Int) = TranscriptItem.TurnChanges(3, (1..count).map { ChangeRecord(3 + it, "add_block", CommandTarget.BlockType("Brick$it")) })

    /**
     * Runs [block] with what a project of the Ball shows.
     */
    private fun ComposeUiTest.withSelection(block: ComposeUiTest.(SelectionController) -> Unit) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        val controller = workspaceController(
            project = CreatorProject(rootDirectory = testDirectory(), name = "game"),
            parentScope = scope,
            ioDispatcher = Dispatchers.IO,
            scanResources = { _, _ -> emptyMap() },
            blockTypeRepository = FakeBlockTypeRepository(listOf(ActorTypeDefinition(name = "Ball"))),
            openGitRepository = { null },
        )
        try {
            waitUntil(timeoutMillis = 5_000) { controller.selection.hasType("Ball") }
            block(controller.selection)
        } finally {
            controller.close()
            scope.cancel()
        }
    }

    @Test
    fun aRowGoesToWhatWasChangedByAClickOrEnterUnlessThereIsNoPlaceToGo() = uiTest {
        withSelection { selection ->
            val listed = TranscriptItem.TurnChanges(
                sinceRevision = 3,
                changes = changes.changes + ChangeRecord(6, "update_project", CommandTarget.Project),
            )
            showing { CompositionLocalProvider(LocalPlaceOpening provides PlaceOpening(selection)) { TurnChangesCard(changes = listed) } }
            onNodeWithText("Paddle", substring = true).assertHasNoClickAction()
            onNodeWithText("Ball", substring = true).assertHasClickAction().performClick()
            waitForIdle()
            assertEquals(RevealedPlace.InType("Ball", 0, 1), selection.revealed.value?.place)
            selection.clear()
            waitForIdle()
            onNodeWithText("Ball", substring = true).requestFocus()
            onNodeWithText("Ball", substring = true).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            assertEquals(RevealedPlace.InType("Ball", 0, 1), selection.revealed.value?.place)
        }
    }

    @Test
    fun aTurnIsUndoneFromItsCardOnceWhileThatCanBeDone() = uiTest {
        var review by mutableStateOf<TranscriptItem.TurnReview.State?>(null)
        var undos = 0
        mainClock.autoAdvance = false
        showing { TurnChangesCard(changes = changes, review = review, showsUndo = true, onUndo = { undos++ }) }
        mainClock.advanceTimeByFrame()
        onNodeWithText("Undo these changes").assertDoesNotExist()
        review = TranscriptItem.TurnReview.State.OFFERED
        mainClock.advanceTimeByFrame()
        saveSnapshot("turn-changes-undo")
        onNodeWithText("Undo these changes").performClick()
        mainClock.advanceTimeByFrame()
        onNodeWithText("Undo these changes").assertIsNotEnabled().performClick()
        assertEquals(1, undos)
        mainClock.advanceTimeBy(11_000)
        onNodeWithText("Undo these changes").assertIsEnabled()
        review = TranscriptItem.TurnReview.State.UNDONE
        mainClock.advanceTimeBy(500)
        onNodeWithText("Undone.").assertExists()
        onNodeWithText("Undo these changes").assertDoesNotExist()
        saveSnapshot("turn-changes-undone")
    }

    @Test
    fun theRestOfATurnIsUndoneFromItsCardToo() = uiTest {
        var review by mutableStateOf(TranscriptItem.TurnReview.State.PARTLY_UNDONE)
        var isBusy by mutableStateOf(true)
        var undos = 0
        showing { TurnChangesCard(changes = changes, review = review, isBusy = isBusy, showsUndo = true, onUndo = { undos++ }) }
        onNodeWithText("Undo the rest").assertIsNotEnabled().performClick()
        assertEquals(0, undos)
        isBusy = false
        waitForIdle()
        saveSnapshot("turn-changes-partly-undone")
        onNodeWithText("Undo the rest").assertIsEnabled().performClick()
        assertEquals(1, undos)
        review = TranscriptItem.TurnReview.State.OTHERS_CHANGES_LEFT
        waitForIdle()
        onNodeWithText("Undone, except what someone else changed at the same time, which stays.").assertExists()
        onNodeWithText("Undo the rest").assertDoesNotExist()
    }

    @Test
    fun whatBecameOfATurnIsSaidWithoutOfferingTheUndoTwice() = uiTest {
        var review by mutableStateOf(TranscriptItem.TurnReview.State.OFFERED)
        showing { TurnChangesCard(changes = changes, review = review, showsUndo = false) }
        onNodeWithText("Undo these changes").assertDoesNotExist()
        review = TranscriptItem.TurnReview.State.PARTLY_UNDONE
        waitForIdle()
        onNodeWithText("Undone, except what was changed again since. Undo that first to undo the rest.").assertExists()
        review = TranscriptItem.TurnReview.State.NOT_UNDONE
        waitForIdle()
        onNodeWithText("These changes can no longer be undone.").assertExists()
        review = TranscriptItem.TurnReview.State.KEPT
        waitForIdle()
        onNodeWithText("Kept.").assertDoesNotExist()
        onNodeWithText("no longer be undone", substring = true).assertDoesNotExist()
    }

    @Test
    fun moreChangesThanTheFirstFewAreListedOnRequest() = uiTest(height = 800) {
        showing { TurnChangesCard(changes = changesOf(23)) }
        onAllNodesWithText("Brick", substring = true).assertCountEquals(8)
        onNodeWithText("Show all 23").performClick()
        waitForIdle()
        onAllNodesWithText("Brick", substring = true).assertCountEquals(23)
        saveSnapshot("turn-changes-expanded")
        onNodeWithText("Show fewer").performClick()
        waitForIdle()
        onAllNodesWithText("Brick", substring = true).assertCountEquals(8)
    }

    @Test
    fun aTurnThatChangedHundredsOfThingsIsSummedUp() = uiTest(height = 2_000) {
        showing { TurnChangesCard(changes = changesOf(500)) }
        onNodeWithText("Show 60 of 500").performClick()
        waitForIdle()
        onAllNodesWithText("Brick", substring = true).assertCountEquals(60)
        onNodeWithText("and 440 more").assertExists()
    }
}
