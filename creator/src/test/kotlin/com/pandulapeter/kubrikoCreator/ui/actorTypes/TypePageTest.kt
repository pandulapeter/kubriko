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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TypePageTest {
    private val low = BlockDefinition.If(ConditionDefinition.Number("hp", Comparison.LESS, NumberValue.Fixed(3f)))
    private val frame = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(low, BlockDefinition.SwitchState("fleeing"), BlockDefinition.End, BlockDefinition.SetNumber("hp", NumberValue.Fixed(5f))))
    private val rules = EventDefinition(
        EventType.DECIDE_STATE,
        blocks = listOf(low, BlockDefinition.SwitchState("fleeing"), BlockDefinition.Else, BlockDefinition.SwitchState("idle"), BlockDefinition.End),
    )
    private val villager = ActorTypeDefinition(
        name = "Villager",
        states = listOf("idle", "fleeing"),
        properties = listOf(PropertyDefinition.Number("hp")),
        events = listOf(frame, EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE), rules),
    )

    private fun paging(definition: BlockTypeDefinition = villager, checks: ComposeUiTest.(EditedType) -> Unit) = uiTest(width = 1400, height = 900) {
        val edited = EditedType(definition)
        showing { CompositionLocalProvider(LocalPageViewSetting provides PageViewSetting(isPage = true, onChange = {})) { edited.Editor() } }
        checks(edited)
    }

    /**
     * What reads as [text] on the page itself, rather than beside it in the Events, the rules, or the palette.
     */
    private fun ComposeUiTest.onPage(text: String) = onAllNodes(
        hasText(text) and SemanticsMatcher("is on the page") { it.boundsInRoot.left in 455f..1200f },
    )

    private fun ComposeUiTest.click(text: String) {
        onAllNodesWithText(text).onLast().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.press(key: Key) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    @Test
    fun everyEventAndBlockReadsAsASentenceAndRulesAreNumbered() = paging {
        listOf("Set hp to 5", "When Space is pressed", "1.", "2.").forEach { onNodeWithText(it).assertExists(it) }
        saveSnapshot("type-page")
    }

    @Test
    fun aClickedSentenceOpensItsFieldsAndAnEditGoesToItsOwnEvent() = paging { edited ->
        click("Set hp to 5")
        saveSnapshot("type-page-opened")
        onNodeWithText("Set hp to 5").assertDoesNotExist()
        assertEquals(villager.events, edited.current.events)
        press(Key.Escape)
        onNodeWithText("Set hp to 5").assertExists()
    }

    @Test
    fun theArrowsGoOnFromOneEventToTheNextWithBlocks() = paging { edited ->
        click("Set hp to 5")
        press(Key.DirectionDown)
        press(Key.Delete)
        assertEquals(frame, edited.current.events.first())
        assertEquals(emptyList(), edited.current.events.last().blocks)
        edited.commands.undo()
        waitForIdle()
        assertEquals(villager.events, edited.current.events)
    }

    @Test
    fun theMenuOfASentenceOfAnotherEventIsForItsOwnBlock() = paging { edited ->
        onNodeWithText("Set hp to 5").performMouseInput { rightClick() }
        waitForIdle()
        click("Duplicate")
        assertEquals(frame.blocks + BlockDefinition.SetNumber("hp", NumberValue.Fixed(5f)), edited.current.events.first().blocks)
        assertEquals(1, edited.undoableSteps)
    }

    @Test
    fun aClickedHeadingShowsWhenItsEventHappens() = paging { edited ->
        onPage("Space").assertCountEquals(0)
        onPage("When Space is pressed").onFirst().performClick()
        waitForIdle()
        onPage("When Space is pressed").onFirst().assertIsSelected()
        onPage("Space").assertCountEquals(1)
        saveSnapshot("type-page-heading")
        assertEquals(0, edited.undoableSteps)
    }

    /**
     * Drags the sentence [from] to [below] the middle of the text [to], with the clock advanced by hand, since the list asks for
     * every frame while something is held near its edges.
     */
    private fun ComposeUiTest.drag(from: String, to: String, below: Float) {
        val source = onPage(from).onLast()
        val start = source.fetchSemanticsNode().boundsInRoot
        val target = onPage(to).onFirst().fetchSemanticsNode().boundsInRoot.center
        mainClock.autoAdvance = false
        source.performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(0f, 12f))
        }
        repeat(3) { mainClock.advanceTimeByFrame() }
        onRoot().performMouseInput { moveTo(Offset(start.center.x, target.y + below)) }
        repeat(3) { mainClock.advanceTimeByFrame() }
        saveSnapshot("type-page-dragging")
        onRoot().performMouseInput { release() }
        mainClock.autoAdvance = true
        waitForIdle()
    }

    @Test
    fun aSentenceDraggedIntoAnotherEventGoesWhereItIsLetGo() = paging { edited ->
        drag("Set hp to 5", to = "Decide the state", below = 14f)
        val (first, _, last) = edited.current.events
        assertEquals(frame.blocks.dropLast(1), first.blocks)
        assertEquals(listOf(BlockDefinition.SetNumber("hp", NumberValue.Fixed(5f))) + rules.blocks, last.blocks)
        assertEquals(1, edited.undoableSteps)
    }

    @Test
    fun theMenuOfACallOfAnotherEventCountsItsOwnPlaces() {
        val hurrying = listOf(BlockDefinition.SetNumber("hp", NumberValue.Fixed(3f)))
        val calling = listOf(BlockDefinition.CallBlock("hurry"))
        val events = listOf(
            frame,
            EventDefinition(EventType.EDGE_TOUCHED, blocks = calling),
            EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = calling),
            EventDefinition(EventType.CUSTOM_BLOCK, name = "hurry", blocks = hurrying),
        )
        paging(villager.copy(events = events)) { edited ->
            onPage("Run hurry").onFirst().performMouseInput { rightClick() }
            waitForIdle()
            click("Put its Blocks back everywhere (2 places)")
            assertEquals(listOf(frame.blocks, hurrying, hurrying), edited.current.events.map { it.blocks })
        }
    }

    @Test
    fun aSentenceDraggedWithinItsEventMovesThere() = paging { edited ->
        drag("Set hp to 5", to = "Every frame", below = 14f)
        assertEquals(listOf(BlockDefinition.SetNumber("hp", NumberValue.Fixed(5f))) + frame.blocks.dropLast(1), edited.current.events.first().blocks)
    }

    @Test
    fun thePageCopiesAsPlainText() = paging { edited ->
        onAllNodesWithText("Every frame").onLast().performMouseInput { rightClick() }
        waitForIdle()
        click("Copy the whole page as text")
        assertEquals(
            """
            Every frame
                If hp is less than 3
                    Switch to fleeing
                End
                Set hp to 5

            When Space is pressed

            Decide the state
                If hp is less than 3
                    Switch to fleeing
                Otherwise
                    Switch to idle
                End
            """.trimIndent(),
            edited.clipboard.text,
        )
    }

    @Test
    fun theBlocksOfASentencesMenuCopyAsPlainText() = paging { edited ->
        onPage("If hp is less than 3").onFirst().performMouseInput { rightClick() }
        waitForIdle()
        click("Copy as text")
        assertEquals("If hp is less than 3\n    Switch to fleeing\nEnd", edited.clipboard.text)
    }

    @Test
    fun aTypeWithoutEventsSaysWhatThePageIsFor() = paging(villager.copy(events = emptyList())) {
        onNodeWithText("Add an Event, and what happens in it is written here.").assertExists()
    }
}
