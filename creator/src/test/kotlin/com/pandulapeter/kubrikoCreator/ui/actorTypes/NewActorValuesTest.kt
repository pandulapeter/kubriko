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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class NewActorValuesTest {
    private val gun = ActorTypeDefinition("Gun")
    private val bullet = ActorTypeDefinition("Bullet", properties = listOf(PropertyDefinition.Number("power", 2f), PropertyDefinition.Toggle("isHot"), PropertyDefinition.TextList("marks")))
    private val wall = ActorTypeDefinition("Wall", properties = listOf(PropertyDefinition.Text("power"), PropertyDefinition.Toggle("isHot")))
    private val scope = BlockScope.of(gun, listOf(gun, bullet, wall))

    @Test
    fun aValueIsGivenFromItsStartingOneAndTakenBack() = uiTest(width = 1100, height = 200) {
        var block by mutableStateOf<BlockDefinition>(BlockDefinition.AddActor(ActorTypeValue.Fixed("Bullet")))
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
        onNodeWithText("Give it a value").performClick()
        onNodeWithText("marks").assertDoesNotExist()
        onNodeWithText("power").performClick()
        waitForIdle()
        assertEquals(listOf<BlockArgument>(BlockArgument.Number("power", NumberValue.Fixed(2f))), (block as BlockDefinition.AddActor).arguments)
        saveSnapshot("new-actor-values")
        onNodeWithContentDescription("Don't give it power").performClick()
        waitForIdle()
        assertEquals(emptyList(), (block as BlockDefinition.AddActor).arguments)
    }

    @Test
    fun choosingAnotherTypeKeepsTheValuesItHasPropertiesFor() {
        val hot = BlockArgument.Toggle("isHot")
        val block = BlockDefinition.AddActor(ActorTypeValue.Fixed("Bullet"), arguments = listOf(BlockArgument.Number("power"), hot))
        assertEquals(listOf<BlockArgument>(hot), block.adding(ActorTypeValue.Fixed("Wall"), scope).arguments)
        assertEquals(emptyList(), block.adding(ActorTypeValue.Property("ammo"), scope).arguments)
    }
}
