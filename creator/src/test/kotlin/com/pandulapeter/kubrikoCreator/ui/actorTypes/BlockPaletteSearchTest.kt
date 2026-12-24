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
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class BlockPaletteSearchTest {
    private val hop = EventDefinition(EventType.CUSTOM_BLOCK, name = "hop", sentence = "Leap over it", category = "Stunts")
    private val bite = EventDefinition(EventType.CUSTOM_BLOCK, name = "bite", category = "Combat")
    private val ball = ActorTypeDefinition(name = "Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME), hop, bite))
    private val customBlocks = callableCustomBlocks(BlockScope.of(ball, listOf(ball)))
    private val selected = mutableListOf<BlockDefinition>()

    private fun searching(checks: ComposeUiTest.() -> Unit) = uiTest(width = 260, height = 480) {
        showing {
            BlockPalette(EventType.EVERY_FRAME, null, BlockTypeKind.ACTOR, customBlocks, BlockDragState(onDrop = { _, _ -> }), onBlockSelected = { selected += it })
        }
        onNodeWithContentDescription("Flow").performClick()
        checks()
    }

    private fun ComposeUiTest.search(query: String) {
        onNode(hasSetTextAction()).performTextReplacement(query)
        waitForIdle()
    }

    @Test
    fun aSearchFindsBlocksOfOtherCategoriesAndAddsTheOneClicked() = searching {
        onNodeWithText("Play a sound").assertDoesNotExist()
        search("sound")
        onNodeWithText("Sound and music").assertExists()
        onNodeWithContentDescription("Flow").assertDoesNotExist()
        saveSnapshot("block-palette-search")
        onNodeWithText("Play a sound").performClick()
        assertEquals<List<BlockDefinition>>(listOf(BlockDefinition.PlaySound()), selected)
    }

    @Test
    fun aCustomBlockIsFoundOnceByItsSentenceOrItsNameUnderItsOwnCategory() = searching {
        listOf("leap", "hop").forEach { query ->
            search(query)
            onAllNodesWithText("Leap over it").assertCountEquals(1)
            onNodeWithText("Stunts").assertExists()
            onNodeWithText("Custom Blocks").assertDoesNotExist()
        }
    }

    @Test
    fun nothingFoundSaysSoAndEscapeBringsTheChosenCategoryBack() = searching {
        search("zzz")
        onNodeWithText("No Block matches.").assertExists()
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithText("Flow").assertExists()
        onNodeWithText("Repeat").assertExists()
        saveSnapshot("block-palette-tabs")
    }

    @Test
    fun theFoldedPaletteKeepsItsSearchWhileAnotherTabIsShown() = uiTest(width = 480, height = 600) {
        val edited = EditedType(ball)
        showing { edited.Editor() }
        onAllNodesWithText("Blocks").onFirst().performClick()
        waitForIdle()
        search("sound")
        onAllNodesWithText("Events").onFirst().performClick()
        waitForIdle()
        onNodeWithText("Play a sound").assertDoesNotExist()
        onAllNodesWithText("Blocks").onFirst().performClick()
        waitForIdle()
        onNodeWithText("Play a sound").assertExists()
    }

    @Test
    fun aTypedSentenceOffersItsBlockWithTheValuesTyped() = uiTest(width = 260, height = 480) {
        val sentences = TypedSentences(BlockScope.of(ball.copy(properties = listOf(PropertyDefinition.Number("hp"))), listOf(ball)), { it.composeKeyName })
        val placed = mutableListOf<BlockElsewhere>()
        showing {
            BlockPalette(
                EventType.EVERY_FRAME,
                null,
                BlockTypeKind.ACTOR,
                customBlocks,
                BlockDragState(onDrop = { _, _ -> }),
                onBlockSelected = { selected += it },
                sentences = sentences,
                elsewhere = { BlocksElsewhere(listOf(BlockElsewhere(PaletteBlock(TimeBlock.Wait(), PaletteTab.BuiltIn(BlockCategory.FLOW)), BlockPlace.Event(EventType.ROUTINE)))) },
                onElsewhereSelected = { placed += it },
            )
        }
        search("if hp < 3")
        saveSnapshot("block-palette-typed")
        onNodeWithText("If hp is less than 3").performClick()
        assertEquals<List<BlockDefinition>>(listOf(BlockDefinition.If(ConditionDefinition.Number("hp", Comparison.LESS, NumberValue.Fixed(3f)))), selected)
        search("wait 2")
        onNodeWithText("Wait 2 seconds").performClick()
        assertEquals<BlockDefinition>(TimeBlock.Wait(NumberValue.Fixed(2f)), placed.single().found.block)
        search("sound")
        onAllNodesWithText("Play a sound").assertCountEquals(1)
    }

    @Test
    fun aCategoryOfTheProjectsOwnIsKnownByItsLetters() = searching {
        listOf("Combat" to "bite", "Stunts" to "Leap over it").forEach { (category, block) ->
            onNodeWithContentDescription(category).performClick()
            waitForIdle()
            onNodeWithText(block).assertExists()
        }
        saveSnapshot("block-palette-own-tabs")
    }

    @Test
    fun noTwoCategoriesOfTheProjectsOwnLookAlike() {
        fun faces(vararg names: String) = ownTabFaces(names.map(PaletteTab::Own)).values.toList()
        assertEquals(listOf("Co", "Cm", "Cb", "BF", "X"), faces("Combat", "Combo", "Combine", "Boss fight", "x"))
    }
}
