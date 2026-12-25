/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class InsertWrittenTest {
    private val greet = EventDefinition(EventType.CUSTOM_BLOCK, name = "greet", sentence = "Greet the player")
    private val stop = BlockDefinition.Stop()
    private val ball = ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(stop, stop))))

    private fun CommandContext.eventsOf(type: String) = blockTypes!!.get(type)!!.events

    private suspend fun CommandContext.written(input: InsertWritten.Input) = assertRoundTrip(Invocation(InsertWritten, input)) { eventsOf(input.actorType) }

    private fun CommandContext.rejectionOf(blocks: List<BlockDefinition> = emptyList(), events: List<EventDefinition> = emptyList(), eventIndex: Int? = 0, type: String = "Ball") =
        InsertWritten.validate(this, InsertWritten.Input(type, eventIndex, 0, blocks, events))

    @Test
    fun aNewCustomBlockAndItsCallAreOneStep() = runTest {
        val (frame, custom) = commandContext(ball).written(InsertWritten.Input("Ball", 0, 1, listOf(BlockDefinition.CallBlock("greet")), listOf(greet)))
        assertEquals(listOf(stop, BlockDefinition.CallBlock("greet"), stop), frame.blocks)
        assertEquals(greet, custom)
    }

    @Test
    fun aTakenNameIsReplacedInTheCallsToo() = runTest {
        val calling = EventDefinition(EventType.EDGE_TOUCHED, blocks = listOf(BlockDefinition.CallBlock("greet")))
        val events = commandContext(ball.copy(events = ball.events + greet)).written(InsertWritten.Input("Ball", 0, 0, listOf(BlockDefinition.CallBlock("greet")), listOf(greet, calling)))
        assertEquals(BlockDefinition.CallBlock("greet2"), events.first().blocks.first())
        assertEquals(listOf(greet, greet.copy(name = "greet2"), calling.copy(blocks = listOf(BlockDefinition.CallBlock("greet2")))), events.drop(1))
    }

    @Test
    fun aTakenNameIsReplacedInWhatReadsItsResultToo() = runTest {
        val power = EventDefinition(EventType.CUSTOM_BLOCK, name = "power", result = CustomBlockResult.NUMBER)
        fun reading(name: String) = BlockDefinition.If(ConditionDefinition.Number("hp", Comparison.LESS, NumberValue.Result(name)))
        val written = listOf(BlockDefinition.SetNumber("hp", NumberValue.Result("power")), reading("power"), BlockDefinition.End)
        val events = commandContext(ball.copy(properties = listOf(PropertyDefinition.Number("hp")), events = ball.events + power)).written(InsertWritten.Input("Ball", 0, 0, written, listOf(power)))
        assertEquals(listOf(BlockDefinition.SetNumber("hp", NumberValue.Result("power2")), reading("power2"), BlockDefinition.End), events.first().blocks.take(3))
    }

    @Test
    fun theFirstOfTwoOfOneNameIsTheOneCalled() = runTest {
        val patrol = EventDefinition(EventType.ROUTINE, routine = "patrol")
        val calls = listOf(BlockDefinition.CallBlock("greet"), RoutineBlock.StartRoutine("patrol"))
        val events = commandContext(ball).written(InsertWritten.Input("Ball", 0, 0, calls, listOf(greet, greet, patrol, patrol)))
        assertEquals(calls, events.first().blocks.take(2))
        assertEquals(listOf("greet", "greet2", "patrol", "patrol2"), events.drop(1).map { it.name ?: it.routine })
    }

    @Test
    fun aTakenRoutineIsReplacedInWhatStartsItToo() = runTest {
        val patrol = EventDefinition(EventType.ROUTINE, routine = "patrol")
        val start = RoutineBlock.StartRoutine("patrol")
        val events = commandContext(ball.copy(events = ball.events + patrol)).written(InsertWritten.Input("Ball", 0, 0, listOf(start), listOf(patrol)))
        assertEquals(RoutineBlock.StartRoutine("patrol2"), events.first().blocks.first())
        assertEquals(listOf("patrol", "patrol2"), events.drop(1).map { it.routine })
    }

    @Test
    fun eventsAloneNeedNoPlace() = runTest {
        assertEquals(ball.events + greet, commandContext(ball).written(InsertWritten.Input("Ball", events = listOf(greet))))
    }

    @Test
    fun whatCantBeThereIsRefused() = runTest {
        val context = commandContext(ball)
        assertEquals(Rejection(CommandProblem.BLOCKS_NOTHING_TO_REPLACE), context.rejectionOf())
        assertNotNull(context.rejectionOf(listOf(BlockDefinition.CallBlock("greet"))), "Nothing is called that.")
        assertNotNull(context.rejectionOf(listOf(stop), eventIndex = null), "Blocks need an Event.")
        assertNotNull(context.rejectionOf(listOf(stop), eventIndex = 1))
        assertEquals(Rejection(CommandProblem.KOTLIN_BODY_NOT_COPIED, "greet"), context.rejectionOf(events = listOf(greet.copy(kotlinBody = true))))
        assertEquals(Rejection(PlacementProblem.EVENT_GAME_STARTED_IN_ACTOR_TYPE), context.rejectionOf(events = listOf(EventDefinition(EventType.GAME_STARTED))))
        assertEquals(Rejection(CommandProblem.PROJECT_TAKES_CUSTOM_BLOCKS), context.rejectionOf(events = listOf(EventDefinition(EventType.EVERY_FRAME)), eventIndex = null, type = ProjectCustomBlocks.TYPE_NAME))
    }

    @Test
    fun aTakenBeatIsReplacedInWhatGoesOnWithItAndAsksAboutIt() = runTest {
        val story = ManagerTypeDefinition("Story", events = listOf(EventDefinition(EventType.BEAT, name = "Opening")))
        val side = ManagerTypeDefinition("SideStory")
        val written = EventDefinition(EventType.BEAT, name = "Opening", blocks = listOf(BlockDefinition.If(ConditionDefinition.Beat("Opening")), StoryBlock.GoToBeat("Opening"), BlockDefinition.End))
        val events = commandContext(story, side).written(InsertWritten.Input("SideStory", events = listOf(written)))
        assertEquals(listOf(written.copy(name = "Opening2", blocks = listOf(BlockDefinition.If(ConditionDefinition.Beat("Opening2")), StoryBlock.GoToBeat("Opening2"), BlockDefinition.End))), events)
    }

    @OptIn(EditorMutation::class)
    @Test
    fun aTakenConversationIsReplacedInWhatGoesOnWithIt() = runTest {
        val greeting = EventDefinition(EventType.CONVERSATION, name = "Greeting")
        val context = commandContext(ball).also { it.blockTypes!!.replaceDefinitions(DefinitionKinds.CONVERSATIONS, put = listOf(greeting)) }
        val written = listOf(greeting, EventDefinition(EventType.CONVERSATION, name = "Farewell", blocks = listOf(ConversationBlock.StartConversation("Greeting"))))
        val conversations = context.assertRoundTrip(Invocation(InsertWritten, InsertWritten.Input(Conversations.TYPE_NAME, events = written))) { context.model.conversations }
        assertEquals(setOf(greeting, greeting.copy(name = "Greeting2"), written[1].copy(blocks = listOf(ConversationBlock.StartConversation("Greeting2")))), conversations.toSet())
    }
}
