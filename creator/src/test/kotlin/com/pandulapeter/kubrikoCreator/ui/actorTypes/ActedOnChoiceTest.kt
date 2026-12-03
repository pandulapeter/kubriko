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

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ActedOnChoiceTest {
    private val ball = ActorTypeDefinition("Ball")
    private val game = ManagerTypeDefinition("Game")
    private val scope = BlockScope.of(ball, listOf(ball, game))
    private val scopeWithOther = scope.copy(otherActor = OtherActor("Ball"))
    private val managerScope = BlockScope.of(game, listOf(ball, game))

    @Test
    fun theOtherActorIsChosenInTheBlocksRow() = uiTest(width = 700, height = 260) {
        var block by mutableStateOf<BlockDefinition>(BlockDefinition.SetVelocity())
        showing {
            Column {
                listOf(block, BlockDefinition.MoveTowardsOther()).forEachIndexed { index, shown ->
                    BlockRow(
                        block = shown,
                        nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
                        scope = scopeWithOther,
                        index = index,
                        dragState = BlockDragState(onDrop = { _, _ -> }),
                        onBlockChange = { if (index == 0) block = it },
                        onRemove = {},
                    )
                }
            }
        }
        onNodeWithText("This Actor").performClick()
        onNodeWithText("The other Actor").performClick()
        waitForIdle()
        assertEquals(BlockDefinition.SetVelocity(onOther = true), block)
        saveSnapshot("acted-on-choice")
    }

    @Test
    fun aManagerTypesBlockOnlySaysItActsOnTheOtherActor() = uiTest(width = 500, height = 80) {
        showing {
            BlockRow(
                block = BlockDefinition.Stop(onOther = true),
                nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
                scope = managerScope.copy(otherActor = OtherActor("Ball")),
                index = 0,
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = {},
                onRemove = {},
            )
        }
        onNodeWithText("The other Actor").assertHasNoClickAction()
        saveSnapshot("acted-on-manager")
    }

    @Test
    fun theChoiceIsOfferedOnlyWhereThereIsOne() {
        val own = BlockDefinition.Stop()
        val onOther = BlockDefinition.Stop(onOther = true)
        assertEquals(listOf(false), actedOnOffered(own, scope))
        assertEquals(listOf(false, true), actedOnOffered(own, scopeWithOther))
        assertEquals(listOf(false, true), actedOnOffered(onOther, scope), "A misplaced choice can be taken back.")
        assertEquals(listOf(true), actedOnOffered(onOther, managerScope.copy(otherActor = OtherActor("Ball"))))
    }
}
