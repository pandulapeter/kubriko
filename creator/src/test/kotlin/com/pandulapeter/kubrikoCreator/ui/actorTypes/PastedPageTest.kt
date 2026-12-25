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
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenPage
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.shortcutKey
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PastedPageTest {
    private val low = BlockDefinition.If(ConditionDefinition.Number("hp", Comparison.LESS, NumberValue.Fixed(3f)))
    private val five = BlockDefinition.SetNumber("hp", NumberValue.Fixed(5f))
    private val stop = BlockDefinition.Stop()
    private val ball = ActorTypeDefinition("Ball", properties = listOf(PropertyDefinition.Number("hp")), events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(five, stop))))

    private fun pasting(text: String, definition: ActorTypeDefinition = ball, checks: ComposeUiTest.(EditedType) -> Unit) = uiTest(width = 1400, height = 900) {
        val edited = EditedType(definition)
        edited.clipboard.text = text
        showing { CompositionLocalProvider(LocalPageViewSetting provides PageViewSetting(isPage = true, onChange = {})) { edited.Editor() } }
        checks(edited)
    }

    private fun ComposeUiTest.click(text: String) {
        onAllNodesWithText(text).onLast().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.pressPaste() {
        onRoot().performKeyInput { withKeyDown(shortcutKey) { pressKey(Key.V) } }
        waitForIdle()
    }

    /**
     * The text is read off the main thread, which no idling waits for.
     */
    private fun ComposeUiTest.awaitText(text: String) = waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun aPageIsShownAsItWasReadAndThenAddedInOneStep() =
        pasting("If hp is less than 3\n    Greet the player\n\nWhen Space is pressed\n    Stop\nWhen the game starts\n    Stop") { edited ->
            click("Set hp to 5")
            pressPaste()
            awaitText("6 lines were read.")
            onNodeWithText("becomes a note").assertExists()
            saveSnapshot("type-page-pasted")
            assertEquals(ball, edited.current)
            click("Add what was read")
            assertEquals(
                listOf(
                    EventDefinition(EventType.EVERY_FRAME, blocks = listOf(five, low, NoteBlock("Greet the player"), BlockDefinition.End, stop)),
                    EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = listOf(stop)),
                ),
                edited.current.events,
            )
            onNodeWithText("Paste text").assertDoesNotExist()
            assertEquals(1, edited.undoableSteps)
            edited.commands.undo()
            waitForIdle()
            assertEquals(ball, edited.current)
        }

    @Test
    fun anEventThatCantBeReadIsShownAsLeftOut() = pasting("Set hp to 5\nWhen it collides with Brick\n    Stop\nEvery frame\n    Stop") { edited ->
        click("Set hp to 5")
        pressPaste()
        awaitText("so it is left out with the lines under it")
        saveSnapshot("type-page-pasted-unknown-event")
        click("Add what was read")
        assertEquals(listOf(listOf(five, five, stop), listOf(stop)), edited.current.events.map { it.blocks })
    }

    @Test
    fun cancelingChangesNothing() = pasting("Stop\nStop") { edited ->
        click("Set hp to 5")
        pressPaste()
        awaitText("2 lines were read.")
        click("Cancel")
        onNodeWithText("Paste text").assertDoesNotExist()
        assertEquals(0, edited.undoableSteps)
    }

    @Test
    fun oneOfSeveralBlocksIsChosen() {
        val greetings = listOf("first", "second").map { EventDefinition(EventType.CUSTOM_BLOCK, name = it, sentence = "Greet the player") }
        pasting("Greet the player\nStop", ball.copy(events = ball.events + greetings)) { edited ->
            click("Set hp to 5")
            pressPaste()
            awaitText("could be")
            saveSnapshot("type-page-pasted-ambiguous")
            val shown = onAllNodesWithText("first").fetchSemanticsNodes().size
            click("first")
            click("second")
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("first").fetchSemanticsNodes().size < shown }
            click("Add what was read")
            assertEquals(listOf(five, BlockDefinition.CallBlock("second"), stop, stop), edited.current.events.first().blocks)
        }
    }

    @Test
    fun whatWasReadBeforeAnotherBlockWasChosenIsNotAdded() {
        val greetings = listOf("first", "second").map { EventDefinition(EventType.CUSTOM_BLOCK, name = it, sentence = "Greet the player") }
        val type = ball.copy(events = ball.events + greetings)
        val waiting = ArrayDeque<Runnable>()
        val held = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                waiting += block
            }
        }
        var added: WrittenPage? = null
        uiTest(width = 1400, height = 900) {
            fun readOn() {
                waitForIdle()
                while (waiting.isNotEmpty()) waiting.removeFirst().run()
                waitForIdle()
            }
            showing { PastedPageDialog(PastedPage("Greet the player", place = null), type, BlockScope.of(type, listOf(type)), place = 0 to 0, onAdded = { page -> null.also { added = page } }, onDismiss = {}, readingDispatcher = held) }
            readOn()
            click("first")
            click("second")
            click("Add what was read")
            assertEquals(null, added)
            readOn()
            click("Add what was read")
            assertEquals(listOf<BlockDefinition>(BlockDefinition.CallBlock("second")), added?.blocks)
        }
    }

    @Test
    fun aTypeWithoutEventsTakesAPageButNotLinesOfNoEvent() = pasting("Stop\nEvery frame\n    Stop", ball.copy(events = emptyList())) { edited ->
        click("Paste text here…")
        awaitText("The lines before the first Event are left out")
        click("Add what was read")
        assertEquals(listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(stop))), edited.current.events)
    }

    @Test
    fun anEventsMenuPastesAtItsEnd() = pasting("Set hp to 5\nStop") { edited ->
        onAllNodesWithText("Every frame").onLast().performMouseInput { rightClick() }
        waitForIdle()
        click("Paste text here…")
        awaitText("2 lines were read.")
        click("Add what was read")
        assertEquals(listOf(five, stop, five, stop), edited.current.events.single().blocks)
    }

    @Test
    fun severalLinesPastedIntoTheLineWrittenAreReadAndOneIsTyped() = pasting("Stop\nStop") { edited ->
        click("Write a line…")
        onNode(hasSetTextAction() and isFocused()).performTextInput("set hp to ")
        edited.clipboard.text = "7\n"
        pressPaste()
        onNodeWithText("set hp to 7").assertExists()
        edited.clipboard.text = "Stop\nStop"
        pressPaste()
        awaitText("2 lines were read.")
        click("Add what was read")
        assertEquals(listOf(five, stop, stop, stop), edited.current.events.single().blocks)
    }

    @Test
    fun copiedBlocksArePastedAsTheyAre() = pasting("") { edited ->
        click("Set hp to 5")
        onRoot().performKeyInput { withKeyDown(shortcutKey) { pressKey(Key.C) } }
        waitForIdle()
        pressPaste()
        onNodeWithText("Paste text").assertDoesNotExist()
        assertEquals(listOf(five, five, stop), edited.current.events.single().blocks)
    }
}
