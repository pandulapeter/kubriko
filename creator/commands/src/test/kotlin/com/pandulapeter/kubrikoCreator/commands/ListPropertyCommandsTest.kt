/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.ListChange
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveProperty
import com.pandulapeter.kubrikoCreator.commands.scenes.ActorValueChanges
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorValues
import com.pandulapeter.kubrikoCreator.commands.scenes.SetSceneValues
import com.pandulapeter.kubrikoCreator.context.BlockNotation
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ListPropertyCommandsTest {
    private val blocks = listOf(
        ListBlock.ChangeTextList("bag", ListChange.ADD, TextValue.Item("bag", NumberValue.Fixed(1f), manager = "Game"), manager = "Game"),
        BlockDefinition.SetNumber("hp", NumberValue.Item("scores", NumberValue.Count("bag", manager = "Game"), manager = "Game")),
        BlockDefinition.If(ConditionDefinition.ListCount("bag", value = NumberValue.Count("scores", manager = "Game"), manager = "Game")),
        BlockDefinition.End,
    )
    private val hero = ActorTypeDefinition("Hero", properties = listOf(PropertyDefinition.Number("hp")), events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = blocks)))
    private val game = ManagerTypeDefinition("Game", properties = listOf(PropertyDefinition.NumberList("scores", listOf(5f, 7f)), PropertyDefinition.TextList("bag", listOf("key", "map"))))

    private fun blocksOf(context: CommandContext) = context.blockTypes!!["Hero"]!!.events.single().blocks

    @Test
    fun renamingAListFollowsEveryUseOfIt() = runTest {
        val context = commandContext(hero, game)
        EditProperty.apply(context, EditProperty.Input("Game", "bag", PropertyDefinition.TextList("sack", listOf("key", "map"))))
        assertEquals(
            listOf(
                ListBlock.ChangeTextList("sack", ListChange.ADD, TextValue.Item("sack", NumberValue.Fixed(1f), manager = "Game"), manager = "Game"),
                BlockDefinition.SetNumber("hp", NumberValue.Item("scores", NumberValue.Count("sack", manager = "Game"), manager = "Game")),
                BlockDefinition.If(ConditionDefinition.ListCount("sack", value = NumberValue.Count("scores", manager = "Game"), manager = "Game")),
                BlockDefinition.End,
            ),
            blocksOf(context),
        )
    }

    @Test
    fun deletingAListRemovesWhatChangesOrChecksItAndLeavesWhatWasReadOfIt() = runTest {
        val context = commandContext(hero, game)
        context.assertRoundTrip(Invocation(RemoveProperty, RemoveProperty.Input("Game", "bag"))) { context.blockTypes!!.types.value }
        assertEquals(listOf<BlockDefinition>(BlockDefinition.SetNumber("hp", NumberValue.Item("scores", NumberValue.Fixed(2f), manager = "Game"))), blocksOf(context))
        val reading = commandContext(hero.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SetNumber("hp", NumberValue.Item("scores", NumberValue.Fixed(1f), manager = "Game")))))), game)
        RemoveProperty.apply(reading, RemoveProperty.Input("Game", "scores"))
        assertEquals(listOf<BlockDefinition>(BlockDefinition.SetNumber("hp", NumberValue.Fixed(7f))), blocksOf(reading))
    }

    @Test
    fun aListIsUsedOnlyWhereItsKindFits() = runTest {
        val context = commandContext(hero, game)
        fun problem(block: BlockDefinition) = AddBlock.validate(context, AddBlock.Input("Hero", 0, block))?.reason
        assertNull(problem(BlockDefinition.SetNumber("hp", NumberValue.Count("bag", manager = "Game"))))
        assertEquals(PlacementProblem.TEXT_LIST_PROPERTY_OF_OTHER_KIND, problem(ListBlock.ChangeTextList("scores", manager = "Game")))
        assertEquals(PlacementProblem.NUMBER_LIST_PROPERTY_OF_OTHER_KIND, problem(BlockDefinition.SetNumber("hp", NumberValue.Item("bag", manager = "Game"))))
        assertEquals(PlacementProblem.LIST_PROPERTY_OF_OTHER_KIND, problem(BlockDefinition.SetNumber("hp", NumberValue.Count("hp"))))
        assertEquals(PlacementProblem.LIST_PROPERTY_MISSING_SIMILAR, problem(ListBlock.ChangeNumberList("score", manager = "Game")))
        assertEquals(CommandProblem.NUMBER_INVALID, AddProperty.validate(context, AddProperty.Input("Hero", PropertyDefinition.NumberList("route", listOf(Float.NaN))))?.reason)
        val withCustomBlock = commandContext(hero.copy(events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "spin"))), game)
        assertEquals(CommandProblem.PARAMETER_KIND_NOT_ALLOWED, AddParameter.validate(withCustomBlock, AddParameter.Input("Hero", "spin", PropertyDefinition.TextList("words")))?.reason)
    }

    @OptIn(EditorMutation::class)
    @Test
    fun aSceneGivesAListItsItems() = runTest {
        val context = commandContext(hero, game)
        context.scenes.write("level", emptyList())
        fun set(value: ActorValueChanges.PropertyValue) = Invocation(SetSceneValues, SetSceneValues.Input("level", "Game", listOf(value)))
        assertEquals(CommandProblem.PROPERTY_VALUE_INVALID, set(ActorValueChanges.PropertyValue("scores", textList = listOf("1"))).validate(context)?.reason)
        assertEquals(CommandProblem.NUMBER_INVALID, set(ActorValueChanges.PropertyValue("scores", numberList = listOf(Float.NaN))).validate(context)?.reason)
        set(ActorValueChanges.PropertyValue("scores", numberList = listOf(1f, 2.5f))).apply(context)
        set(ActorValueChanges.PropertyValue("bag", textList = emptyList())).apply(context)
        assertEquals("""{"scores":[1.0,2.5],"bag":[]}""", SceneDocument.parse(context.scenes.read("level")!!).single().state)
    }

    @OptIn(EditorMutation::class, ExperimentalCoroutinesApi::class)
    @Test
    fun onlyTypingIntoOneItemIsOneUndoStep() = runTest {
        val context = commandContext(hero.copy(properties = listOf(PropertyDefinition.TextList("bag", listOf("a")))), game)
        val hero = SceneActorEntry("Hero", """{"bag":["a"]}""", "hero")
        context.scenes.write("level", listOf(hero))
        fun value(items: List<String>) = listOf(ActorValueChanges.PropertyValue("bag", textList = items))
        val changes = listOf<(List<String>) -> Invocation<*>>(
            { Invocation(EditProperty, EditProperty.Input("Hero", "bag", PropertyDefinition.TextList("bag", it))) },
            { Invocation(SetActorValues, SetActorValues.Input("level", "hero", properties = value(it))) },
            { Invocation(SetSceneValues, SetSceneValues.Input("level", "Game", value(it))) },
        )
        val steps = listOf(listOf("key", "map"), listOf("key", "map", ""), listOf("key", "map", "r"), listOf("key", "map", "rope"), listOf("keys", "map", "rope"), listOf("map", "rope"), listOf("mop", "rope"))
        changes.forEach { change ->
            val executor = CommandExecutor(context, testScope())
            steps.forEach { executor.dispatch(change(it)) }
            advanceUntilIdle()
            assertEquals(steps.size - 1, executor.history.value.undoable.size, "Only r and rope are one step.")
        }
    }

    @Test
    fun aDeletedPropertysPositionBecomesTheWholeNumberItIsSavedAs() = runTest {
        val reading = listOf(BlockDefinition.SetNumber("hp", NumberValue.Item("scores", NumberValue.Property("slot"), manager = "Game")))
        val context = commandContext(hero.copy(properties = hero.properties + PropertyDefinition.Number("slot", 1.5f), events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = reading))), game)
        RemoveProperty.apply(context, RemoveProperty.Input("Hero", "slot"))
        assertEquals(listOf<BlockDefinition>(BlockDefinition.SetNumber("hp", NumberValue.Item("scores", NumberValue.Fixed(2f), manager = "Game"))), blocksOf(context))
    }

    @Test
    fun theBlocksReadAsSentences() {
        assertEquals(
            listOf("Add item 1 of bag of Game to bag of Game", "Set hp to item (the number of items of bag of Game) of scores of Game", "If the number of items of bag of Game is more than the number of items of scores of Game"),
            blocks.dropLast(1).map(BlockNotation::of),
        )
        assertEquals("Remove every item of bag", BlockNotation.of(ListBlock.ChangeTextList("bag", ListChange.CLEAR)))
    }
}
