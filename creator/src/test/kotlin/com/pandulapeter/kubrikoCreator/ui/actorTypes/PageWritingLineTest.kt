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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.DescriptionWriter
import com.pandulapeter.kubrikoCreator.ui.LocalDescriptionWriter
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PageWritingLineTest {
    private val low = BlockDefinition.If(ConditionDefinition.Number("hp", Comparison.LESS, NumberValue.Fixed(3f)))
    private val five = BlockDefinition.SetNumber("hp", NumberValue.Fixed(5f))
    private val empty = ActorTypeDefinition("Ball", properties = listOf(PropertyDefinition.Number("hp")), events = listOf(EventDefinition(EventType.EVERY_FRAME)))
    private val prompts = mutableListOf<String>()

    private fun writing(definition: ActorTypeDefinition = empty, isAiEnabled: Boolean = true, checks: ComposeUiTest.(EditedType) -> Unit) = uiTest(width = 1400, height = 900) {
        val edited = EditedType(definition)
        showing {
            CompositionLocalProvider(
                LocalPageViewSetting provides PageViewSetting(isPage = true, onChange = {}),
                LocalDescriptionWriter provides DescriptionWriter(isBusy = false, write = prompts::add),
                LocalIsAiEnabled provides isAiEnabled,
            ) { edited.Editor() }
        }
        checks(edited)
    }

    private val line get() = hasSetTextAction() and isFocused()

    private fun ComposeUiTest.click(text: String) {
        onAllNodesWithText(text).onLast().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.type(text: String) {
        onNode(line).performTextInput(text)
        waitForIdle()
    }

    private fun ComposeUiTest.press(key: Key) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.write(text: String) {
        type(text)
        press(Key.Enter)
    }

    @Test
    fun linesAreWrittenOneAfterTheOtherAndIntoTheSectionTheyOpen() = writing { edited ->
        click("Write a line…")
        type("if hp < 3")
        saveSnapshot("type-page-writing")
        press(Key.Enter)
        saveSnapshot("type-page-writing-next")
        write("set hp to 5")
        write("end")
        write("stop")
        assertEquals(listOf(low, five, BlockDefinition.End, BlockDefinition.Stop()), edited.current.events.single().blocks)
        assertEquals(3, edited.undoableSteps, "Leaving the section changes nothing.")
        onNode(line).assertIsFocused()
        press(Key.Escape)
        onNode(line).assertDoesNotExist()
    }

    @Test
    fun aLineThatIsNoSentenceBecomesANoteOrACustomBlockInOneStep() = writing { edited ->
        click("Write a line…")
        type("Greet the player")
        saveSnapshot("type-page-writing-unknown")
        press(Key.Enter)
        assertEquals(listOf<BlockDefinition>(NoteBlock("Greet the player")), edited.current.events.single().blocks)
        type("Wave at everyone")
        press(Key.DirectionDown)
        press(Key.Enter)
        val (frame, custom) = edited.current.events
        assertEquals(BlockDefinition.CallBlock("waveAtEveryone"), frame.blocks.last())
        assertEquals(EventDefinition(EventType.CUSTOM_BLOCK, name = "waveAtEveryone", sentence = "Wave at everyone"), custom)
        assertEquals(2, edited.undoableSteps)
        assertEquals(emptyList(), prompts)
    }

    @Test
    fun theAssistantIsAskedToPutBlocksInTheNotesPlaceOnlyWhileAiIsOn() {
        writing { edited ->
            click("Write a line…")
            type("Greet the player")
            click("Keep it as a note, and ask the assistant to turn it into Blocks")
            assertEquals(listOf<BlockDefinition>(NoteBlock("Greet the player")), edited.current.events.single().blocks)
            assertEquals(listOf("In Ball, under “Every frame”, there is a note saying “Greet the player”. Put the Blocks that do what it says in its place."), prompts)
        }
        writing(isAiEnabled = false) {
            click("Write a line…")
            type("Greet the player")
            onNodeWithText("Keep it as a note, and ask the assistant to turn it into Blocks").assertDoesNotExist()
        }
    }

    @Test
    fun shiftEnterWritesAfterTheSentenceSelected() = writing(empty.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(five, BlockDefinition.Stop()))))) { edited ->
        click("Set hp to 5")
        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Enter) } }
        waitForIdle()
        write("set hp to 7")
        assertEquals(listOf(five, BlockDefinition.SetNumber("hp", NumberValue.Fixed(7f)), BlockDefinition.Stop()), edited.current.events.single().blocks)
    }

    @Test
    fun aLineLeftEmptyGoesAndOneWithTextStays() = writing(empty.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME), EventDefinition(EventType.EDGE_TOUCHED)))) {
        click("Write a line…")
        onAllNodesWithText("Write a line…").fetchSemanticsNodes().let { assertEquals(1, it.size, "The other Event still offers one.") }
        onNode(hasSetTextAction() and hasText("Find a Block")).performClick()
        waitForIdle()
        assertEquals(2, onAllNodesWithText("Write a line…").fetchSemanticsNodes().size)
        click("Write a line…")
        type("set hp")
        onNode(hasSetTextAction() and hasText("Find a Block")).performClick()
        waitForIdle()
        onNodeWithText("set hp").assertExists()
    }
}
