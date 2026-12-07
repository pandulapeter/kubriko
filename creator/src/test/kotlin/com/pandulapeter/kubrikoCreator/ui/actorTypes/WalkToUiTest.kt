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
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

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
    }

    @Test
    fun theOtherActorIsOfferedOnlyWhereThereIsOneUnlessChosenAlready() {
        assertEquals(listOf(PlaceValue.Point(), PlaceValue.Start, PlaceValue.Nearest()), placesOffered(scope, PlaceValue.Start))
        assertEquals(listOf(PlaceValue.Point(), PlaceValue.Start, PlaceValue.Other, PlaceValue.Nearest()), placesOffered(scope, PlaceValue.Other))
        assertEquals(listOf(PlaceValue.Point(), PlaceValue.Start, PlaceValue.Other, PlaceValue.Nearest()), placesOffered(scope.copy(otherActor = OtherActor("Goblin")), PlaceValue.Start))
    }
}
