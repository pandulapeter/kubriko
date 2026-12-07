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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SightConditionUiTest {
    private val guard = ActorTypeDefinition(name = "Guard")
    private val types = listOf(guard, ActorTypeDefinition(name = "Goblin"), ActorTypeDefinition(name = "Wall"), ManagerTypeDefinition(name = "Game"))

    @Test
    fun anIfLooksForTheChosenTypePastTheBlockingTypesAdded() = uiTest(width = 900, height = 400) {
        var block by mutableStateOf<BlockDefinition>(BlockDefinition.If())
        showing {
            BlockRow(
                block = block,
                nesting = BlockNesting(0, BlockNesting.Role.OPENS),
                scope = BlockScope.of(guard, types),
                index = 0,
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = { block = it },
                onRemove = {},
            )
        }
        onNodeWithText("By chance").performClick()
        onNodeWithText("It can see an Actor of").performClick()
        waitForIdle()
        onNodeWithText("Choose an Actor type").performClick()
        onNodeWithText("Goblin").performClick()
        waitForIdle()
        onNodeWithContentDescription("Add an Actor type that blocks its sight").performClick()
        waitForIdle()
        assertEquals(BlockDefinition.If(ConditionDefinition.CanSee("Goblin", blockedBy = listOf("Wall"))), block, "A new row starts with a type, never none.")
        onNodeWithText("Choose an Actor type").assertDoesNotExist()
        assertEquals(BlockDefinition.If(ConditionDefinition.CanSee("Goblin", blockedBy = listOf("Wall"))), block)
        saveSnapshot("sight-condition")
        onNodeWithContentDescription("Remove this Actor type").performClick()
        waitForIdle()
        assertEquals(BlockDefinition.If(ConditionDefinition.CanSee("Goblin")), block)
    }

    @Test
    fun aNewBlockingTypeIsOneTheConditionDoesNotNameYetLeavingOutTheActorsOwn() {
        val names = listOf("Guard", "Goblin", "Wall", "Bush")
        assertEquals("Wall", newBlockerOf(ConditionDefinition.CanSee("Goblin"), names, ownType = "Guard"))
        assertEquals("Bush", newBlockerOf(ConditionDefinition.CanSee("Goblin", blockedBy = listOf("Wall")), names, ownType = "Guard"))
        assertEquals("Guard", newBlockerOf(ConditionDefinition.CanSee("Goblin", blockedBy = listOf("Wall", "Bush")), names, ownType = "Guard"), "With none left, the first.")
        assertEquals("Guard", newBlockerOf(ConditionDefinition.CanSee("Guard"), listOf("Guard"), ownType = "Guard"))
    }

    @Test
    fun aManagerTypeIsNotOfferedSight() = uiTest(width = 900, height = 300) {
        val game = types.last() as ManagerTypeDefinition
        showing {
            BlockRow(
                block = BlockDefinition.If(),
                nesting = BlockNesting(0, BlockNesting.Role.OPENS),
                scope = BlockScope.of(game, types),
                index = 0,
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = {},
                onRemove = {},
            )
        }
        onNodeWithText("By chance").performClick()
        onNodeWithText("It can see an Actor of").assertDoesNotExist()
    }
}
