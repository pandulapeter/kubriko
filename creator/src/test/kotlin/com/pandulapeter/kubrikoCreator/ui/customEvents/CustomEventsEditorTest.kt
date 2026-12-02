/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.customEvents

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.customEvents.CreateCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.DeleteCustomEvent
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CustomEventsEditorTest {
    private val hit = CustomEventDefinition("Hit", description = "Something hit it.", parameters = listOf(PropertyDefinition.Number("damage", 1f)), hasSender = true)
    private val levelUp = CustomEventDefinition("LevelUp")
    private val enemy = ActorTypeDefinition("Enemy", events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit")))
    private val player = ActorTypeDefinition("Player", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SendEvent("Hit", EventReceivers.EVERYONE)))))

    @Test
    fun itListsTheCustomEventsAndShowsTheFirstWithWhoSendsAndReceivesIt() = uiTest(width = 1000, height = 600) {
        val commands = mutableListOf<Invocation<*>>()
        showing {
            CustomEventsEditor(
                customEvents = listOf(levelUp, hit),
                types = listOf(enemy, player),
                onCommand = { invocation, _ -> commands += invocation },
                onCommandIfValid = { commands += it; null },
            )
        }
        onAllNodesWithText("Something hit it.").assertCountEquals(2)
        onNodeWithText("Sent by Player").assertExists()
        onNodeWithText("Received by Enemy").assertExists()
        saveSnapshot("custom-events-editor")
        onNodeWithText("LevelUp").performClick()
        waitForIdle()
        onNodeWithText("Nothing sends it yet.").assertExists()
        onNodeWithContentDescription("Delete custom Event").performClick()
        onNodeWithContentDescription("New custom Event").performClick()
        waitForIdle()
        assertEquals(listOf(DeleteCustomEvent.Input("LevelUp"), CreateCustomEvent.Input("NewEvent")), commands.map { it.input })
    }

    @Test
    fun withNoneItSaysWhatOneIs() = uiTest(width = 800, height = 400) {
        showing { CustomEventsEditor(customEvents = emptyList(), types = emptyList(), onCommand = { _, _ -> }, onCommandIfValid = { null }) }
        onNodeWithText("No custom Events yet", substring = true).assertExists()
    }
}
