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
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.context.projectMistakes
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The routines of states and the Blocks that take time in them: where each can be, and what renaming or deleting the state
 * does to its routine.
 */
class RoutineCommandsTest {
    private val guard = ActorTypeDefinition(
        name = "Guard",
        states = listOf("patrolling", "resting"),
        properties = listOf(PropertyDefinition.Number("pause")),
        events = listOf(
            EventDefinition(EventType.STATE_ROUTINE, state = "patrolling", blocks = listOf(BlockDefinition.WithActors("Guard"), BlockDefinition.End)),
            EventDefinition(EventType.EVERY_FRAME),
        ),
    )
    private val game = ManagerTypeDefinition(name = "Game")

    @Test
    fun aRoutineBelongsToAStateOfAnActorType() = runTest {
        val context = commandContext(guard, game)
        fun validate(type: String, state: String?) = Invocation(AddEvent, AddEvent.Input(type, EventType.STATE_ROUTINE, state = state)).validate(context)
        assertNull(validate("Guard", "resting"))
        assertEquals(Rejection(PlacementProblem.EVENT_STATE_ROUTINE_IN_MANAGER_TYPE), validate("Game", null))
    }

    @Test
    fun aStateHasOneRoutineAndANewOneIsTheFirstStatesWithout() = runTest {
        val context = commandContext(guard)
        assertEquals(
            Rejection(CommandProblem.ROUTINE_TAKEN, "patrolling", "Guard"),
            Invocation(AddEvent, AddEvent.Input("Guard", EventType.STATE_ROUTINE, state = "patrolling")).validate(context),
        )
        val added = context.assertRoundTrip(Invocation(AddEvent, AddEvent.Input("Guard", EventType.STATE_ROUTINE))) { context.blockTypes!!.actorType("Guard")!!.events.last() }
        assertEquals("resting", added.state)
        val both = commandContext(guard.copy(events = guard.events + EventDefinition(EventType.STATE_ROUTINE, state = "resting")))
        assertEquals(Rejection(CommandProblem.ROUTINE_TAKEN, "patrolling", "Guard"), Invocation(SetEventState, SetEventState.Input("Guard", 2, "patrolling")).validate(both))
        assertNull(Invocation(SetEventState, SetEventState.Input("Guard", 2, "resting")).validate(both), "Keeping its own state is no second routine.")
        val twice = guard.copy(events = guard.events + EventDefinition(EventType.STATE_ROUTINE, state = "patrolling"))
        assertEquals(
            listOf(" events[2]: Guard already has the routine of patrolling, and a state has only one: put these Blocks into that one."),
            commandContext(twice).projectMistakes().map { "${it.place}: ${it.reason}" }.filter { "routine" in it },
            "Only the second one is the mistake.",
        )
    }

    @Test
    fun theBlocksThatTakeTimeWorkOnlyInARoutineOutsideItsWithActorsSections() = runTest {
        val context = commandContext(guard, game)
        fun validate(event: Int, block: BlockDefinition, index: Int, type: String = "Guard") = Invocation(AddBlock, AddBlock.Input(type, event, block, index)).validate(context)
        listOf(TimeBlock.Wait(), TimeBlock.WaitUntil(ConditionDefinition.InState("resting")), TimeBlock.RepeatForever).forEach { block ->
            assertNull(validate(0, block, 0), "$block in the routine")
            assertNull(validate(0, block, 2), "$block after the section")
            assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_AMONG_ACTORS), validate(0, block, 1), "$block in the section")
            assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_OUTSIDE_ROUTINE), validate(1, block, 0), "$block every frame")
        }
        assertEquals(Rejection(PlacementProblem.BLOCK_RUN_PARENT_EVENT_IN_ROUTINE), validate(0, BlockDefinition.RunParentEvent, 0))
    }

    @Test
    fun aWaitIsNeverNegativeNorAnEdge() = runTest {
        val context = commandContext(guard)
        fun validate(seconds: NumberValue) = Invocation(AddBlock, AddBlock.Input("Guard", 0, TimeBlock.Wait(seconds), 0)).validate(context)
        assertNull(validate(NumberValue.Fixed(0f)))
        assertNull(validate(NumberValue.Property("pause")))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), validate(NumberValue.Fixed(-1f)))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), validate(NumberValue.Fixed(Float.POSITIVE_INFINITY)))
        assertEquals(Rejection(CommandProblem.NUMBER_EDGE_NOT_TAKEN), validate(NumberValue.Edge(SceneEdge.TOP)))
    }

    @Test
    fun aRoutineHasNoLocalValues() = runTest {
        val context = commandContext(guard)
        assertEquals(
            Rejection(PlacementProblem.LOCALS_IN_ROUTINE),
            Invocation(SetLocalValue, SetLocalValue.Input("Guard", 0, value = PropertyDefinition.Number("count"))).validate(context),
        )
        assertNull(Invocation(SetLocalValue, SetLocalValue.Input("Guard", 1, value = PropertyDefinition.Number("count"))).validate(context))
    }

    @Test
    fun aRoutineFollowsItsStatesRenameAndGoesWithIt() = runTest {
        val context = commandContext(guard)
        fun routine() = context.blockTypes!!.actorType("Guard")!!.events.filter { it.type == EventType.STATE_ROUTINE }
        assertEquals(listOf("walking"), context.assertRoundTrip(Invocation(RenameState, RenameState.Input("Guard", "patrolling", "walking"))) { routine().map { it.state } })
        assertEquals(emptyList(), context.assertRoundTrip(Invocation(DeleteState, DeleteState.Input("Guard", "walking"))) { routine() })
    }
}
