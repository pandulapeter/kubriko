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
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class WalkToUiTest {
    private val villager = ActorTypeDefinition(name = "Villager")
    private val types = listOf(villager, ActorTypeDefinition(name = "Goblin"))
    private val scope = BlockScope.of(villager, types)

    @Test
    fun aWalkGoesToThePlaceChosenWithItsOwnFields() = uiTest(width = 900, height = 300) {
        var block by mutableStateOf<BlockDefinition>(MovingBlock.WalkTo())
        showing {
            BlockRow(
                block = block,
                nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
                scope = scope,
                index = 0,
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = { block = it },
                onRemove = {},
            )
        }
        saveSnapshot("walk-to-point")
        onNodeWithText("A point").performClick()
        onNodeWithText("The nearest").performClick()
        waitForIdle()
        onNodeWithText("Choose an Actor type").performClick()
        onNodeWithText("Goblin").performClick()
        waitForIdle()
        assertEquals(MovingBlock.WalkTo(PlaceValue.Nearest("Goblin")), block)
        saveSnapshot("walk-to-nearest")
        onNodeWithText("The nearest").performClick()
        onAllNodesWithText("The nearest").onLast().performClick()
        waitForIdle()
        assertEquals(MovingBlock.WalkTo(PlaceValue.Nearest("Goblin")), block, "Choosing the same kind keeps what it holds.")
        onNodeWithText("The nearest").performClick()
        onNodeWithText("The Marker named").performClick()
        waitForIdle()
        onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("exit")
        waitForIdle()
        assertEquals(MovingBlock.WalkTo(PlaceValue.Marker(TextValue.Fixed("exit"))), block)
        saveSnapshot("walk-to-marker")
    }

    @Test
    fun eachMovingBlockTakesItsOwnNumbersBesideItsPlaceAndSpeed() = uiTest(width = 1100, height = 300) {
        var block by mutableStateOf<BlockDefinition>(MovingBlock.Follow(PlaceValue.Nearest("Goblin")))
        showing {
            BlockRow(
                block = block,
                nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
                scope = scope,
                index = 0,
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = { block = it },
                onRemove = {},
            )
        }
        onNodeWithText("Within").assertExists()
        onNodeWithText("50").performTextReplacement("80")
        waitForIdle()
        assertEquals(MovingBlock.Follow(PlaceValue.Nearest("Goblin"), distance = NumberValue.Fixed(80f)), block)
        saveSnapshot("follow")
        block = MovingBlock.KeepAway(PlaceValue.Start)
        waitForIdle()
        onNodeWithText("At least").assertExists()
        onNodeWithText("150").performTextReplacement("90")
        waitForIdle()
        assertEquals(MovingBlock.KeepAway(PlaceValue.Start, speed = NumberValue.Fixed(90f)), block)
        saveSnapshot("keep-away")
        block = MovingBlock.Wander()
        waitForIdle()
        onNodeWithText("Pausing").assertExists()
        onNodeWithText("1").performTextReplacement("2.5")
        waitForIdle()
        assertEquals(MovingBlock.Wander(pauseSeconds = NumberValue.Fixed(2.5f)), block)
        saveSnapshot("wander")
        block = MovingBlock.TurnTowards(PlaceValue.Start)
        waitForIdle()
        onNodeWithText("degrees per second").assertExists()
        onNodeWithText("180").performTextReplacement("45")
        waitForIdle()
        assertEquals(MovingBlock.TurnTowards(PlaceValue.Start, speed = NumberValue.Fixed(45f)), block)
        saveSnapshot("turn-towards")
        block = MovingBlock.Patrol(listOf(PlaceValue.Start))
        waitForIdle()
        onNodeWithContentDescription("Add a place to patrol through").performClick()
        waitForIdle()
        assertEquals(MovingBlock.Patrol(listOf(PlaceValue.Start, PlaceValue.Point())), block)
        saveSnapshot("patrol")
        onAllNodesWithContentDescription("Remove this place")[0].performClick()
        waitForIdle()
        assertEquals(MovingBlock.Patrol(listOf(PlaceValue.Point())), block)
        onNodeWithContentDescription("Remove this place").assertDoesNotExist()
        block = MovingBlock.SlowToStop()
        waitForIdle()
        onNodeWithText("300").performTextReplacement("120")
        waitForIdle()
        assertEquals(MovingBlock.SlowToStop(NumberValue.Fixed(120f)), block)
        saveSnapshot("slow-to-stop")
    }

    @Test
    fun theOtherActorIsOfferedOnlyWhereThereIsOneUnlessChosenAlready() {
        assertEquals(listOf(PlaceValue.Point(), PlaceValue.Start, PlaceValue.Nearest(), PlaceValue.Marker()), placesOffered(scope, PlaceValue.Start))
        assertEquals(listOf(PlaceValue.Point(), PlaceValue.Start, PlaceValue.Other, PlaceValue.Nearest(), PlaceValue.Marker()), placesOffered(scope, PlaceValue.Other))
        assertEquals(listOf(PlaceValue.Point(), PlaceValue.Start, PlaceValue.Other, PlaceValue.Nearest(), PlaceValue.Marker()), placesOffered(scope.copy(otherActor = OtherActor("Goblin")), PlaceValue.Start))
        val manager = scope.copy(kind = BlockTypeKind.MANAGER)
        assertEquals(listOf(PlaceValue.Point()), placesOffered(manager, PlaceValue.Point()), "A Manager type isn't in a Scene.")
        assertEquals(listOf(PlaceValue.Point(), PlaceValue.Start), placesOffered(manager, PlaceValue.Start))
        listOf(PlaceValue.Start, PlaceValue.Nearest("Goblin"), PlaceValue.Marker(), PlaceValue.Other).forEach { assertTrue(isPlaceMissing(it, manager), "$it") }
        listOf(PlaceValue.Point(), PlaceValue.Start, PlaceValue.Marker()).forEach { assertFalse(isPlaceMissing(it, scope), "$it") }
    }

    @Test
    fun theConditionAboutTheActorWentAfterTellsGoneFromStillThere() = uiTest(width = 900, height = 300) {
        var condition by mutableStateOf<ConditionDefinition>(ConditionDefinition.LostActor())
        showing { ConditionParameters(condition, scope) { condition = it } }
        saveSnapshot("lost-actor-condition")
        onNodeWithText("was gone").performClick()
        onNodeWithText("was still there").performClick()
        waitForIdle()
        assertEquals(ConditionDefinition.LostActor(isLost = false), condition)
    }

    @Test
    fun removingAPlaceLeavesTheOthersAsTheyWereTyped() = uiTest(width = 1100, height = 300) {
        var block by mutableStateOf<BlockDefinition>(MovingBlock.Patrol(listOf(PlaceValue.Point(NumberValue.Fixed(10f)), PlaceValue.Point(NumberValue.Fixed(200f)))))
        showing { PatrolParameters(block as MovingBlock.Patrol, scope) { block = it } }
        onNodeWithText("200").performTextReplacement("250")
        waitForIdle()
        onNodeWithText("250").assertIsFocused()
        onAllNodesWithContentDescription("Remove this place")[0].performClick()
        waitForIdle()
        assertEquals(MovingBlock.Patrol(listOf(PlaceValue.Point(NumberValue.Fixed(250f)))), block)
        onNodeWithText("250").assertExists()
        onNodeWithText("10").assertDoesNotExist()
    }
}
