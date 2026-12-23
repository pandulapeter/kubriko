/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class PlaceTextsTest {
    private val ball = ActorTypeDefinition(
        name = "Ball",
        events = listOf(
            EventDefinition(EventType.COLLISION, otherActorType = "Brick", blocks = listOf(BlockDefinition.SetVelocity(), BlockDefinition.RemoveSelf, BlockDefinition.SetVelocity())),
            EventDefinition(EventType.COLLISION, otherActorType = "Paddle", state = "falling"),
            EventDefinition(EventType.CUSTOM_BLOCK, name = "bounce"),
            EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.A),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = "com.example.Parent.onHit"),
        ),
    )

    @Test
    fun aPlaceIsNamedByWhatItsEventReactsToAndTheKindOfItsBlock() = uiTest {
        showingPlaces(
            { typePlaceText("Ball") },
            { typePlaceText("Ball", eventIndex = 0) },
            { typePlaceText("Ball", eventIndex = 1) },
            { typePlaceText("Ball", eventIndex = 2) },
            { typePlaceText("Ball", eventIndex = 3) },
            { typePlaceText("Ball", eventIndex = 4) },
            { typePlaceText("Ball", eventIndex = 0, blockIndex = 1) },
            { typePlaceText("Ball", eventIndex = 0, blockIndex = 2) },
        )
        onNodeWithText("Ball").assertExists()
        onNodeWithText("Ball › When it collides with: Brick").assertExists()
        onNodeWithText("Ball › When it collides with: Paddle while falling").assertExists()
        onNodeWithText("Ball › bounce").assertExists()
        onNodeWithText("Ball › When a key is pressed: A").assertExists()
        onNodeWithText("Ball › When it receives a custom Event: onHit").assertExists()
        onNodeWithText("Ball › When it collides with: Brick › Remove this Actor").assertExists()
        onNodeWithText("Ball › When it collides with: Brick › Set velocity (Block 3)").assertExists()
    }

    @Test
    fun aPlaceThatIsGoneIsCountedFromOne() = uiTest {
        showingPlaces(
            { typePlaceText("Ball", eventIndex = 5) },
            { typePlaceText("Ball", eventIndex = 1, blockIndex = 0) },
            { typePlaceText("Ghost", eventIndex = 1) },
            { typePlaceText(ProjectCustomBlocks.TYPE_NAME, eventIndex = 0) },
        )
        onNodeWithText("Ball, Event 6").assertExists()
        onNodeWithText("Ball, Event 2, Block 1").assertExists()
        onNodeWithText("Ghost, Event 2").assertExists()
        onNodeWithText("Shared Blocks, Event 1").assertExists()
    }

    @Test
    fun onlyABlockWithAnotherOfItsKindInItsEventIsNumbered() {
        assertEquals(BlockPlace(BlockKind.SET_VELOCITY, number = 1), typePlacePartsOf(ball, 0, 0)?.block)
        assertEquals(BlockPlace(BlockKind.REMOVE_SELF, number = null), typePlacePartsOf(ball, 0, 1)?.block)
        assertEquals(BlockPlace(BlockKind.SET_VELOCITY, number = 3), typePlacePartsOf(ball, 0, 2)?.block)
        assertNull(typePlacePartsOf(ball, 0, 3))
        assertNull(typePlacePartsOf(ball, 5, null))
        assertNull(typePlacePartsOf(null, 0, null))
    }

    @Test
    fun aUsageAndAnAiStepWordTheSamePlaceTheSameWay() = uiTest {
        showingPlaces(
            { UsagePlace.InModel(RelationPlace.Type("Ball", 0, 1)).text() },
            { CommandTarget.BlockType("Ball", 0, 1).description() },
        )
        onAllNodesWithText("Ball › When it collides with: Brick › Remove this Actor").assertCountEquals(2)
    }

    @Test
    fun anEditElsewhereDoesntWordAPlaceAgain() = uiTest {
        var types by mutableStateOf<List<BlockTypeDefinition>>(listOf(ball))
        val placeTypes = PlaceTypes { types }
        var wordings = 0
        showing {
            CompositionLocalProvider(LocalPlaceTypes provides placeTypes) {
                Text(typePlaceText("Ball", eventIndex = 0, blockIndex = 1))
                SideEffect { wordings++ }
            }
        }
        waitForIdle()
        val before = wordings
        types = listOf(ball.copy(description = "What the player hits.", events = ball.events.dropLast(1)))
        waitForIdle()
        assertEquals(before, wordings)
        types = listOf(ball.copy(events = listOf(ball.events.first().copy(otherActorType = "Wall"))))
        onNodeWithText("Ball › When it collides with: Wall › Remove this Actor").assertExists()
    }

    private fun ComposeUiTest.showingPlaces(vararg places: @Composable () -> String) {
        val placeTypes = PlaceTypes { listOf(ball) }
        showing {
            CompositionLocalProvider(LocalPlaceTypes provides placeTypes) {
                Column { places.forEach { Text(it()) } }
            }
        }
    }
}
