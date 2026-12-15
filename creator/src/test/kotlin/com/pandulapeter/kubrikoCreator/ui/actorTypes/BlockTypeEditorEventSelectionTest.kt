/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class BlockTypeEditorEventSelectionTest {
    private val added = EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.Log("added-blocks")))
    private val update = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Log("update-blocks")))
    private val keyPressed = EventDefinition(EventType.KEY_PRESSED, KeyChoice.A, blocks = listOf(BlockDefinition.Log("key-blocks")))
    private var definition by mutableStateOf(ActorTypeDefinition(name = "Ball", events = listOf(added, update)))

    private fun showingEditor(
        onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit = { _, _ -> },
        identity: Any? = null,
        onEventShown: (index: Int?, type: EventType?) -> Unit = { _, _ -> },
        width: Int = 1200,
        checks: ComposeUiTest.() -> Unit,
    ) = uiTest(width = width, height = 700) {
        showing {
            BlockTypeEditor(
                definition = definition,
                scope = BlockScope.of(definition, listOf(definition)),
                sprites = SpriteChoices(),
                inheritance = Inheritance(),
                isChangedByHand = false,
                onCommand = onCommand,
                currentDefinition = { definition },
                onCommandIfValid = { null },
                onTypeSelected = {},
                identity = identity ?: definition.name,
                onEventShown = onEventShown,
            )
        }
        checks()
    }

    private fun ComposeUiTest.selectEveryFrame() {
        onAllNodesWithText("Every frame").onFirst().performClick()
        waitForIdle()
        onNodeWithText("update-blocks").assertExists()
    }

    private fun ComposeUiTest.addAnEvent() {
        onNodeWithContentDescription("Add Event").performClick()
        waitForIdle()
        onNodeWithText("When a key is pressed").performClick()
        waitForIdle()
    }

    @Test
    fun anEventInsertedBeforeTheSelectedOneLeavesTheSelectionOnIt() = showingEditor(onCommand = { _, _ -> }) {
        selectEveryFrame()
        definition = definition.copy(events = listOf(keyPressed, added, update))
        waitForIdle()
        onNodeWithText("update-blocks").assertExists()
        saveSnapshot("event-selection-after-insert")
    }

    @Test
    fun renamingTheTypeKeepsTheShownEvent() {
        val shown = mutableListOf<Pair<String, Int?>>()
        showingEditor(identity = 1, onEventShown = { index, _ -> shown += definition.name to index }) {
            selectEveryFrame()
            definition = definition.copy(name = "Puck")
            waitForIdle()
            onNodeWithText("Puck").assertExists()
            onNodeWithText("update-blocks").assertExists()
            assertEquals("Puck" to 1, shown.last(), "what is shown is told under the new name")
        }
    }

    @Test
    fun anotherTypeShownInItsPlaceStartsOver() = showingEditor {
        selectEveryFrame()
        definition = definition.copy(name = "Puck")
        waitForIdle()
        onNodeWithText("added-blocks").assertExists()
    }

    @Test
    fun renamingTheTypeKeepsTheTabShownInTheNarrowLayout() = showingEditor(identity = 1, width = 620) {
        onNodeWithText("Details").performClick()
        waitForIdle()
        onNodeWithText("Appearance").assertExists()
        definition = definition.copy(name = "Puck")
        waitForIdle()
        onNodeWithText("Appearance").assertExists()
    }

    @Test
    fun aRejectedAddSelectsNothingNew() = showingEditor(onCommand = { _, _ -> }) {
        selectEveryFrame()
        addAnEvent()
        onNodeWithText("update-blocks").assertExists()
    }

    @Test
    fun aSuccessfulAddSelectsTheNewEvent() = showingEditor(
        onCommand = { _, onSuccess ->
            definition = definition.copy(events = definition.events + keyPressed)
            onSuccess()
        },
    ) {
        selectEveryFrame()
        addAnEvent()
        onNodeWithText("key-blocks").assertExists()
    }

    @Test
    fun anAddWaitingBehindTheAisChangesSelectsTheEventItAdded() {
        showingEditor(
            onCommand = { _, onSuccess ->
                definition = definition.copy(events = definition.events - added)
                definition = definition.copy(events = definition.events + keyPressed)
                onSuccess()
                definition = definition.copy(events = definition.events + update.copy(blocks = listOf(BlockDefinition.Log("later-blocks"))))
            },
        ) {
            selectEveryFrame()
            addAnEvent()
            onNodeWithText("key-blocks").assertExists()
            onNodeWithText("later-blocks").assertDoesNotExist()
        }
    }

    @Test
    fun anAddSucceedingAfterTheNewEventIsShownSelectsIt() {
        var success: (() -> Unit)? = null
        showingEditor(
            onCommand = { _, onSuccess ->
                definition = definition.copy(events = definition.events + keyPressed)
                success = onSuccess
            },
        ) {
            selectEveryFrame()
            addAnEvent()
            onNodeWithText("update-blocks").assertExists()
            runOnIdle { success!!.invoke() }
            waitForIdle()
            onNodeWithText("key-blocks").assertExists()
        }
    }
}
