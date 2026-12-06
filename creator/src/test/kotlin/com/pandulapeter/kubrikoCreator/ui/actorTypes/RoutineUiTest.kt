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
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class RoutineUiTest {
    private val guard = ActorTypeDefinition(name = "Guard", states = listOf("patrolling", "resting"))

    @Test
    fun theBlocksThatTakeTimeShowWhatTheyWaitFor() = uiTest(width = 520, height = 260) {
        val routine = EventDefinition(EventType.STATE_ROUTINE, state = "patrolling")
        val scope = BlockScope.of(guard, listOf(guard)).forEvent(routine)
        val changed = mutableListOf<BlockDefinition>()
        val blocks = listOf(TimeBlock.RepeatForever, TimeBlock.Wait(NumberValue.Fixed(1.5f)), TimeBlock.WaitUntil(ConditionDefinition.InState("resting")), BlockDefinition.End)
        val nesting = BlockNesting.of(blocks).first
        showing {
            Column {
                blocks.forEachIndexed { index, block ->
                    BlockRow(block = block, nesting = nesting[index], scope = scope, index = index, dragState = BlockDragState(onDrop = { _, _ -> }), onBlockChange = { changed += it }, onRemove = {})
                }
            }
        }
        onNodeWithText("Repeat forever").assertExists()
        onNodeWithText("Wait until").assertExists()
        saveSnapshot("routine-blocks")
        onNodeWithText("resting").performClick()
        onNodeWithText("patrolling").performClick()
        assertEquals(listOf<BlockDefinition>(TimeBlock.WaitUntil(ConditionDefinition.InState("patrolling"))), changed)
    }
}
