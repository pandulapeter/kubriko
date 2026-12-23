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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.ListChange
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.foundation.FieldEdits
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ListPropertyFieldsTest {
    private val hero = ActorTypeDefinition("Hero", properties = listOf(PropertyDefinition.NumberList("scores"), PropertyDefinition.TextList("bag"), PropertyDefinition.Number("hp")))

    @Test
    fun itemsAreAddedChangedAndRemoved() = uiTest(height = 200) {
        var items by mutableStateOf(listOf("key", "map"))
        showing { TextListField("Starts with", items, { items = it }) }
        onNodeWithContentDescription("Add an item").performClick()
        waitForIdle()
        assertEquals(listOf("key", "map", ""), items)
        onNode(hasSetTextAction() and hasText("map")).performTextReplacement("rope")
        waitForIdle()
        saveSnapshot("item-list")
        onAllNodesWithContentDescription("Remove this item").onFirst().performClick()
        waitForIdle()
        assertEquals(listOf("rope", ""), items)
        onNode(hasSetTextAction() and hasText("rope")).assertExists()
        onNodeWithText("key").assertDoesNotExist()
    }

    @Test
    fun aNumberItemHasNoEmptyLabelBesideIt() = uiTest(height = 200) {
        showing { NumberListField("Starts with", listOf(4f, 7f), {}) }
        onNodeWithText("4").assertExists()
        assertEquals(0, onAllNodes(hasText("") and !hasSetTextAction(), useUnmergedTree = true).fetchSemanticsNodes().size, "no empty label takes room before the number")
        saveSnapshot("number-list-field")
    }

    @Test
    fun aChangeMadeBeforeTheModelReportsTheLastOneKeepsBoth() = uiTest(height = 200) {
        var items by mutableStateOf(listOf(1f))
        val changes = mutableListOf<List<Float>>()
        showing { NumberListField("Starts with", items, { changes += it }) }
        repeat(2) {
            onNodeWithContentDescription("Add an item").performClick()
            waitForIdle()
        }
        items = changes.first()
        waitForIdle()
        onNodeWithContentDescription("Add an item").performClick()
        waitForIdle()
        assertEquals(listOf(1f, 0f, 0f, 0f), changes.last())
        items = listOf(9f)
        waitForIdle()
        onNodeWithText("9").assertExists()
        onAllNodesWithContentDescription("Remove this item").fetchSemanticsNodes().let { assertEquals(1, it.size) }
    }

    @Test
    fun whatIsTypedIntoAnItemThatIsRemovedWhileItWaitsIsNotShownInTheNextOne() = uiTest(height = 200) {
        val changes = mutableListOf<List<String>>()
        showing {
            TextListField("Starts with", listOf("key", "map"), {
                changes += it
                FieldEdits.holding()
            })
        }
        onNode(hasSetTextAction() and hasText("key")).performTextReplacement("lock")
        waitForIdle()
        onAllNodesWithContentDescription("Remove this item").onFirst().performClick()
        waitForIdle()
        onNodeWithText("lock").assertDoesNotExist()
        onNode(hasSetTextAction() and hasText("map")).performTextReplacement("rope")
        waitForIdle()
        assertEquals(listOf(listOf("lock", "map"), listOf("map"), listOf("rope")), changes)
    }

    @Test
    fun aListBlockTakesAValueOnlyToAddOrRemoveIt() = uiTest(width = 900, height = 400) {
        var block by mutableStateOf<BlockDefinition>(ListBlock.ChangeTextList("bag", value = TextValue.Fixed("key")))
        showing {
            Column {
                Row(block) { block = it }
                Row(BlockDefinition.If(ConditionDefinition.ListCount("bag"))) {}
                Row(BlockDefinition.If(ConditionDefinition.TextList("bag", TextValue.Item("bag")))) {}
                Row(ListBlock.ChangeNumberList("scores", value = NumberValue.Item("scores", NumberValue.Count("bag")))) {}
            }
        }
        saveSnapshot("list-blocks")
        onAllNodesWithText("add").onFirst().performClick()
        onNodeWithText("remove the first item").performClick()
        waitForIdle()
        assertEquals(ListBlock.ChangeTextList("bag", ListChange.REMOVE_FIRST), block)
        onNodeWithText("key").assertDoesNotExist()
    }

    @Test
    fun aNumberCanBeTheNumberOfItemsOfAnyList() = uiTest(width = 900, height = 300) {
        var block by mutableStateOf<BlockDefinition>(BlockDefinition.SetNumber("hp"))
        showing { Row(block) { block = it } }
        onNodeWithContentDescription("Kind of number").performClick()
        onNodeWithText("A list's number of items").performClick()
        waitForIdle()
        onNodeWithText("Choose a Property").performClick()
        onNodeWithText("scores").assertExists()
        onNodeWithText("bag").performClick()
        waitForIdle()
        assertEquals(BlockDefinition.SetNumber("hp", NumberValue.Count("bag")), block)
    }

    @Composable
    private fun Row(block: BlockDefinition, onChange: (BlockDefinition) -> Unit) = BlockRow(
        block = block,
        nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
        scope = BlockScope.of(hero, listOf(hero)),
        index = 0,
        dragState = BlockDragState(onDrop = { _, _ -> }),
        onBlockChange = onChange,
        onRemove = {},
    )
}
