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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberRole
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_parameter_x
import kubriko.creator.generated.resources.block_parameter_y
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class NumberValueFieldTest {
    private val ball = ActorTypeDefinition(name = "Ball", properties = listOf(PropertyDefinition.Number("speed")))
    private val game = ManagerTypeDefinition(name = "Game", properties = listOf(PropertyDefinition.Number("level")))
    private val scope = BlockScope.of(ball, listOf(ball, game))

    @Test
    fun theKindButtonIsAListInsideTheFieldThatEnterOpens() = uiTest(width = 640, height = 360) {
        showing(ThemeChoice.LIGHT) {
            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                NumberValueField(Res.string.block_parameter_x, NumberValue.Fixed(200f), scope, NumberRole.X, onValueChange = {})
                NumberValueField(Res.string.block_parameter_y, NumberValue.Property("speed"), scope, NumberRole.Y, onValueChange = {})
                TextValueField(TextValue.Fixed("Hello"), scope, fieldWidth = 160.dp) {}
                ToggleValueField(ToggleValue.Fixed(true), scope, onValueChange = {}) { Text("On") }
            }
        }
        val button = onAllNodesWithContentDescription("Kind of number")[0]
        button.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList))
        button.requestFocus()
        saveSnapshot("value-kind-buttons")
        button.performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNodeWithText("A random number").assertExists()
    }

    @Test
    fun theKindMenuTurnsANumberRandomAndThenIntoAProperty() = uiTest(width = 640, height = 360) {
        var block by mutableStateOf<BlockDefinition>(BlockDefinition.SetVelocity(x = NumberValue.Fixed(200f)))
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
        onAllNodesWithContentDescription("Kind of number")[0].performClick()
        onNodeWithText("A random number").performClick()
        waitForIdle()
        assertEquals(BlockDefinition.SetVelocity(x = NumberValue.Random(0f, 200f)), block)
        onNodeWithText("From").assertExists()
        onNodeWithText("To").assertExists()
        saveSnapshot("number-value-random")
        onAllNodesWithContentDescription("Kind of number")[0].performClick()
        onNodeWithText("A Property's value").performClick()
        waitForIdle()
        assertEquals(BlockDefinition.SetVelocity(x = NumberValue.Property()), block)
        onNodeWithText("Choose a Property").performClick()
        onNodeWithText("level of Game").performClick()
        waitForIdle()
        assertEquals(BlockDefinition.SetVelocity(x = NumberValue.Property("level", manager = "Game")), block)
        saveSnapshot("number-value-property")
        onAllNodesWithContentDescription("Kind of number")[0].performClick()
        onNodeWithText("A number").performClick()
        waitForIdle()
        assertEquals(BlockDefinition.SetVelocity(x = NumberValue.Fixed(0f)), block)
    }

    @Test
    fun aFieldOfWholeNumbersOffersOneRandomKind() = uiTest(width = 640, height = 360) {
        showing {
            Column {
                BlockRow(
                    block = BlockDefinition.Repeat(times = NumberValue.Random(1f, 4f)),
                    nesting = BlockNesting(0, BlockNesting.Role.OPENS),
                    scope = scope,
                    index = 0,
                    dragState = BlockDragState(onDrop = { _, _ -> }),
                    onBlockChange = {},
                    onRemove = {},
                )
            }
        }
        onAllNodesWithContentDescription("Kind of number")[0].performClick()
        onNodeWithText("A random number").assertExists()
        onNodeWithText("A random whole number").assertDoesNotExist()
        onNodeWithText("An edge of the Scene").assertDoesNotExist()
        saveSnapshot("number-value-whole-menu")
    }

    @Test
    fun theKindMenuPlacesANumberAtAnEdgeAndThenBetweenTwo() = uiTest(width = 900, height = 360) {
        var block by mutableStateOf<BlockDefinition>(BlockDefinition.AddActor(ActorTypeValue.Fixed("Ball"), x = NumberValue.Fixed(10f), isRelative = false))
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
        onAllNodesWithContentDescription("Kind of number")[0].performClick()
        onNodeWithText("An edge of the Scene").performClick()
        waitForIdle()
        assertEquals(BlockDefinition.AddActor(ActorTypeValue.Fixed("Ball"), x = NumberValue.Edge(), isRelative = false), block)
        onNodeWithText("Left edge").performClick()
        onNodeWithText("Right edge").performClick()
        waitForIdle()
        assertEquals(BlockDefinition.AddActor(ActorTypeValue.Fixed("Ball"), x = NumberValue.Edge(SceneEdge.RIGHT), isRelative = false), block)
        onAllNodesWithContentDescription("Kind of number")[1].performClick()
        onNodeWithText("An edge of the Scene").performClick()
        waitForIdle()
        assertEquals(NumberValue.Edge(SceneEdge.TOP), (block as BlockDefinition.AddActor).y)
        onNodeWithText("Top edge").performClick()
        onNodeWithText("Bottom edge").assertExists()
        onNodeWithText("Left edge").assertDoesNotExist()
        onNodeWithText("Bottom edge").performClick()
        waitForIdle()
        assertEquals(BlockDefinition.AddActor(ActorTypeValue.Fixed("Ball"), x = NumberValue.Edge(SceneEdge.RIGHT), y = NumberValue.Edge(SceneEdge.BOTTOM), isRelative = false), block)
        saveSnapshot("number-value-edge")
        onAllNodesWithContentDescription("Kind of number")[0].performClick()
        onNodeWithText("A random number between edges").performClick()
        waitForIdle()
        assertEquals(
            BlockDefinition.AddActor(ActorTypeValue.Fixed("Ball"), x = NumberValue.BetweenEdges(SceneEdge.RIGHT, to = SceneEdge.LEFT), y = NumberValue.Edge(SceneEdge.BOTTOM), isRelative = false),
            block,
        )
        saveSnapshot("number-value-between-edges")
    }

    @Test
    fun aFractionTypedIntoAWholeNumberIsShownAsAnErrorAndNotTaken() = uiTest(width = 640, height = 200) {
        var block by mutableStateOf<BlockDefinition>(BlockDefinition.Repeat(times = NumberValue.Fixed(3f)))
        showing {
            BlockRow(
                block = block,
                nesting = BlockNesting(0, BlockNesting.Role.OPENS),
                scope = scope,
                index = 0,
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = { block = it },
                onRemove = {},
            )
        }
        val field = onNode(hasSetTextAction())
        field.requestFocus()
        field.performTextReplacement("2.5")
        waitForIdle()
        assertEquals(BlockDefinition.Repeat(times = NumberValue.Fixed(3f)), block)
        onNodeWithText("2.5").assertExists()
        saveSnapshot("number-value-not-whole")
        field.performTextReplacement("4")
        waitForIdle()
        assertEquals(BlockDefinition.Repeat(times = NumberValue.Fixed(4f)), block)
    }
}
