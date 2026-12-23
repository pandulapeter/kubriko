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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * An Event whose own fields are taller than the editor, whose Blocks have to stay in reach.
 */
@OptIn(ExperimentalTestApi::class)
class TallEventSectionTest {
    private val attack = EventDefinition(
        type = EventType.CUSTOM_BLOCK,
        name = "attack",
        parameters = List(8) { PropertyDefinition.Number("amount${it + 1}") },
        locals = List(5) { PropertyDefinition.Number("count${it + 1}") },
        blocks = List(6) { BlockDefinition.Log("block-${it + 1}") },
    )
    private val edited = EditedType(ActorTypeDefinition("Enemy", events = listOf(attack)))
    private val blocks get() = edited.current.events.single().blocks

    private fun ComposeUiTest.blockList(): SemanticsNodeInteraction = onNode(hasScrollToNodeAction() and hasAnyDescendant(hasText("Local values") or hasText("block-", substring = true) or hasText("Parameters")))

    private fun atEverySize(checks: ComposeUiTest.(name: String) -> Unit) {
        listOf(Triple(1280, 720, ThemeChoice.DARK), Triple(NARROW_EDITOR_WIDTH, 500, ThemeChoice.LIGHT)).forEach { (width, height, theme) ->
            uiTest(width, height) {
                showing(theme) { edited.Editor() }
                checks("$width")
            }
        }
    }

    @Test
    fun theLastBlockIsScrolledTo() = atEverySize { name ->
        saveSnapshot("event-section-tall-$name")
        blockList().performScrollToNode(hasText("block-6") and hasSetTextAction())
        onNodeWithText("block-6").assertIsDisplayed()
        saveSnapshot("event-section-tall-$name-scrolled")
    }

    @Test
    fun aBlockClickedInThePaletteIsScrolledTo() = uiTest(1280, 720) {
        showing { edited.Editor() }
        onNodeWithContentDescription("Actors").performClick()
        waitForIdle()
        onNodeWithText("Remove this Actor").performClick()
        waitForIdle()
        assertEquals(BlockDefinition.RemoveSelf, blocks.last())
        onAllNodesWithText("Remove this Actor")[0].assertIsDisplayed()
        onNodeWithText("block-6").assertIsDisplayed()
    }

    @Test
    fun aNewBlockHeldAtTheBottomScrollsToTheBlocksAndIsDroppedAfterTheLast() = dragFromPalette(frames = 600) {
        assertEquals(BlockDefinition.RemoveSelf, blocks.last())
        onNodeWithText("block-6").assertIsDisplayed()
    }

    @Test
    fun aNewBlockDroppedOnTheFieldsGoesFirstAndIsScrolledTo() = dragFromPalette(frames = 2, height = 100f) {
        assertEquals(BlockDefinition.RemoveSelf, blocks.first())
        onAllNodesWithText("Remove this Actor").assertCountEquals(2).onFirst().assertIsDisplayed()
    }

    /**
     * Holds a new Block over the Blocks' column for [frames], at [height] above the bottom of the editor, and lets it go.
     */
    private fun dragFromPalette(frames: Int, height: Float = 8f, checks: ComposeUiTest.() -> Unit) = uiTest(1280, 720) {
        showing { edited.Editor() }
        onNodeWithContentDescription("Actors").performClick()
        waitForIdle()
        val entry = onNodeWithText("Remove this Actor").fetchSemanticsNode().boundsInRoot
        val list = blockList().fetchSemanticsNode().boundsInRoot
        mainClock.autoAdvance = false
        onRoot().performMouseInput {
            moveTo(entry.center)
            press()
            moveBy(Offset(0f, 30f))
            moveTo(Offset(list.center.x, list.bottom - height))
        }
        repeat(frames) { mainClock.advanceTimeByFrame() }
        onRoot().performMouseInput { release() }
        mainClock.autoAdvance = true
        waitForIdle()
        checks()
    }

    @Test
    fun aBlockHeldAtTheTopScrollsNoFurtherThanTheFirst() = uiTest(1280, 720) {
        showing { edited.Editor() }
        blockList().performScrollToNode(hasText("block-6") and hasSetTextAction())
        waitForIdle()
        val list = blockList().fetchSemanticsNode().boundsInRoot
        val handle = onAllNodesWithContentDescription("Drag to move").onFirst()
        val from = handle.fetchSemanticsNode().boundsInRoot
        mainClock.autoAdvance = false
        handle.performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(0f, 30f))
            moveTo(Offset(from.center.x, list.top + 4f) - from.topLeft)
        }
        repeat(300) { mainClock.advanceTimeByFrame() }
        onNodeWithText("block-1").assertIsDisplayed()
        handle.performMouseInput { release() }
        mainClock.autoAdvance = true
        waitForIdle()
    }

    @Test
    fun theBlockAHighlightPointsAtIsScrolledTo() = uiTest(1280, 720) {
        var highlight by mutableStateOf<ActorTypeHighlight?>(null)
        showing { edited.Editor(highlight) }
        highlight = ActorTypeHighlight(key = 1, eventIndex = 0, blockIndex = 5)
        waitForIdle()
        onNodeWithText("block-6").assertIsDisplayed()
    }

    private companion object {
        /**
         * What the narrowest window leaves the editor beside the sidebar.
         */
        const val NARROW_EDITOR_WIDTH = 739
    }
}
