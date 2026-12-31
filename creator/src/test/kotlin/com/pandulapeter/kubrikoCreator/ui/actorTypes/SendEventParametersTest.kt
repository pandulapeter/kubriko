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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SendEventParametersTest {
    private val spawner = ActorTypeDefinition(name = "Spawner")
    private val hit = CustomEventDefinition("Hit", parameters = listOf(PropertyDefinition.Number("damage", 1f)))
    private val scope = BlockScope.of(spawner, listOf(spawner)).copy(customEvents = mapOf("Hit" to hit))

    private fun ComposeUiTest.showingSend(eventType: EventType, onBlockChange: (BlockDefinition) -> Unit = {}, block: () -> BlockDefinition) = showing {
        BlockRow(
            block = block(),
            nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
            scope = scope.forEvent(EventDefinition(eventType)),
            index = 0,
            dragState = BlockDragState(onDrop = { _, _ -> }),
            onBlockChange = onBlockChange,
            onRemove = {},
        )
    }

    @Test
    fun aSendFromAnAddedEventSaysItWaitsForTheOthers() = uiTest(width = 900, height = 200) {
        showingSend(EventType.ADDED_TO_SCENE) { BlockDefinition.SendEvent("Hit") }
        onNodeWithText("Hit").assertExists()
        onNodeWithText("once every Actor added with this one has started").assertExists()
        saveSnapshot("send-event-after-starts")
    }

    @Test
    fun aSendFromTheFrameSaysNothingOfWhenAndChoosingTheEventGivesItsParameters() = uiTest(width = 900, height = 200) {
        var block by mutableStateOf<BlockDefinition>(BlockDefinition.SendEvent())
        showingSend(EventType.EVERY_FRAME, onBlockChange = { block = it }) { block }
        onNodeWithText("once every Actor added with this one has started").assertDoesNotExist()
        onNodeWithText("Choose a custom Event").performClick()
        onNodeWithText("Hit").performClick()
        waitForIdle()
        assertEquals("Hit", (block as BlockDefinition.SendEvent).event)
        onNodeWithText("damage").assertExists()
    }

    @Test
    fun onlyAnActorSendsToItselfAndOnlyWhereThereIsAnotherActorToIt() {
        assertEquals(listOf(EventReceivers.EVERYONE, EventReceivers.ACTORS_OF_TYPE, EventReceivers.THIS), receiversOffered(scope, EventReceivers.EVERYONE))
        val manager = scope.copy(kind = BlockTypeKind.MANAGER)
        assertEquals(listOf(EventReceivers.EVERYONE, EventReceivers.ACTORS_OF_TYPE), receiversOffered(manager, EventReceivers.EVERYONE))
        assertEquals(listOf(EventReceivers.EVERYONE, EventReceivers.ACTORS_OF_TYPE, EventReceivers.THIS), receiversOffered(manager, EventReceivers.THIS), "A misplaced choice stays offered.")
        val collision = scope.forEvent(EventDefinition(EventType.COLLISION, otherActorType = "Spawner"))
        assertEquals(EventReceivers.entries.toList(), receiversOffered(collision, EventReceivers.EVERYONE))
    }
}
