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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.TurnIntoBlock
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TurnIntoBlockTest {
    private val hurry = { value: Float -> BlockDefinition.SetNumber("speed", NumberValue.Fixed(value)) }
    private val ball = ActorTypeDefinition(
        "Ball",
        properties = listOf(PropertyDefinition.Number("speed")),
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(hurry(3f))), EventDefinition(EventType.EDGE_TOUCHED, blocks = listOf(hurry(7f)))),
    )

    @Test
    fun aBlocksMenuTurnsItIntoACustomBlockWithTheValuePicked() = uiTest(width = 1100, height = 800) {
        val edited = EditedType(ball)
        showing { edited.Editor() }
        onAllNodesWithContentDescription("Drag to move").onFirst().performMouseInput { rightClick() }
        onNodeWithText("Turn into a Block…").performClick()
        waitForIdle()
        val confirm = onNode(hasText("Turn into a Block") and hasClickAction())
        onNode(hasSetTextAction() and hasText("doSomething")).performTextReplacement("hurry up")
        confirm.assertIsNotEnabled()
        onNode(hasSetTextAction() and hasText("hurry up")).performTextReplacement("hurry")
        waitForIdle()
        onNodeWithText("Run hurry").assertExists()
        onNode(isToggleable() and hasText("3")).performClick()
        waitForIdle()
        onNodeWithText("Run hurry, with amount set to 3").assertExists()
        saveSnapshot("turn-into-block")
        onNode(hasSetTextAction() and hasText("hurry")).performTextReplacement("hurry up")
        waitForIdle()
        confirm.assertIsNotEnabled()
        onNodeWithText("Run hurry, with amount set to 3").assertExists()
        onNode(isToggleable() and hasText("the same Blocks", substring = true)).assertExists()
        saveSnapshot("turn-into-block-refused-name")
        onNode(hasSetTextAction() and hasText("hurry up")).performTextReplacement("hurry")
        waitForIdle()
        onNode(isToggleable() and hasText("the same Blocks", substring = true)).performClick()
        confirm.assertIsEnabled().performClick()
        waitForIdle()
        fun call(value: Float) = BlockDefinition.CallBlock("hurry", arguments = listOf(BlockArgument.Number("amount", NumberValue.Fixed(value))))
        assertEquals(listOf(listOf(call(3f)), listOf(call(7f)), listOf(BlockDefinition.SetNumber("speed", NumberValue.Property("amount")))), edited.current.events.map { it.blocks })
        assertEquals(1, edited.undoableSteps)
    }

    @Test
    fun theDialogFollowsItsBlocksWhenOthersArePutBeforeThem() = uiTest(width = 1100, height = 800) {
        val edited = EditedType(ball)
        showing { edited.Editor() }
        openDialog()
        edited.commands.dispatch(Invocation(AddBlock, AddBlock.Input("Ball", 0, BlockDefinition.Stop(), index = 0)))
        waitForIdle()
        onNode(hasText("Turn into a Block") and hasClickAction()).performClick()
        waitForIdle()
        assertEquals(listOf(BlockDefinition.Stop(), BlockDefinition.CallBlock("doSomething")), edited.current.events.first().blocks)
        assertEquals(listOf<BlockDefinition>(hurry(3f)), edited.current.events.last().blocks)
    }

    @Test
    fun theDialogClosesOnceItsBlocksAreNoLongerWhatItWasOpenedOn() = uiTest(width = 1100, height = 800) {
        val edited = EditedType(ball)
        showing { edited.Editor() }
        openDialog()
        edited.commands.dispatch(Invocation(EditBlock, EditBlock.Input("Ball", 0, 0, hurry(9f))))
        waitForIdle()
        onNode(hasText("Turn into a Block") and hasClickAction()).assertDoesNotExist()
        assertEquals(ball.events.size, edited.current.events.size)
    }

    @Test
    fun theNameIsTypedAtOnceAndEnterConfirmsIt() = uiTest(width = 1100, height = 800) {
        val edited = EditedType(ball)
        showing { edited.Editor() }
        openDialog()
        onNode(hasSetTextAction() and hasText("doSomething")).assertIsFocused().performTextInput("hurry")
        waitForIdle()
        onNode(hasSetTextAction() and hasText("hurry")).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf<BlockDefinition>(BlockDefinition.CallBlock("hurry")), edited.current.events.first().blocks)
        onNode(hasText("Turn into a Block") and hasClickAction()).assertDoesNotExist()
    }

    @Test
    fun whyItCantBeDoneIsSeenInAShortWindow() = uiTest(width = 900, height = 420) {
        val blocks = List(12) { hurry(it.toFloat()) }
        showing {
            TurnIntoBlockDialog(
                blocks = blocks,
                scopes = List(blocks.size) { BlockScope.of(ball, listOf(ball)) },
                owners = listOf("Ball"),
                previewOf = { TurnIntoBlock.Preview(Rejection(CommandProblem.RESOURCE_TAKEN, "hurry")) },
                onTurn = { null },
                onDismiss = {},
            )
        }
        waitForIdle()
        saveSnapshot("turn-into-block-short-window")
        onNodeWithText("hurry", substring = true).assertIsDisplayed()
        onNode(hasSetTextAction() and hasText("doSomething")).assertIsDisplayed()
    }

    private fun ComposeUiTest.openDialog() {
        onAllNodesWithContentDescription("Drag to move").onFirst().performMouseInput { rightClick() }
        onNodeWithText("Turn into a Block…").performClick()
        waitForIdle()
        onNode(hasText("Turn into a Block") and hasClickAction()).assertExists()
    }

    @Test
    fun aCallsMenuPutsItsBlocksBackHereOrEverywhere() = uiTest(width = 1100, height = 800) {
        val call = BlockDefinition.CallBlock("hurry")
        val custom = EventDefinition(EventType.CUSTOM_BLOCK, name = "hurry", blocks = listOf(hurry(3f)))
        val edited = EditedType(ball.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(call)), EventDefinition(EventType.EDGE_TOUCHED, blocks = listOf(call)), custom)))
        showing { edited.Editor() }
        onAllNodesWithContentDescription("Drag to move").onFirst().performMouseInput { rightClick() }
        onNodeWithText("Put its Blocks back here").assertExists()
        saveSnapshot("put-blocks-back")
        onNodeWithText("Put its Blocks back everywhere (2 places)").performClick()
        waitForIdle()
        assertEquals(listOf(listOf(hurry(3f)), listOf(hurry(3f))), edited.current.events.map { it.blocks })
    }
}
