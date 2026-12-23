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
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.context.projectMistakes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.putProjectBlock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Routines with a name and the Blocks starting and stopping them: their names across a family, and what renaming or
 * removing one does to the Blocks naming it.
 */
@OptIn(EditorMutation::class)
class NamedRoutineCommandsTest {
    private val patrol = EventDefinition(EventType.ROUTINE, routine = "patrol")
    private val startsPatrol = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(RoutineBlock.StartRoutine("patrol"), RoutineBlock.StopRoutine("patrol"), BlockDefinition.Kotlin("if (_runPatrolRoutineStep == -1) println()")))
    private val animal = ActorTypeDefinition("Animal", events = listOf(patrol))
    private val cat = ActorTypeDefinition("Cat", parent = "Animal", events = listOf(startsPatrol))
    private val game = ManagerTypeDefinition("Game")

    private fun CommandContext.blocksOf(type: String) = blockTypes!![type]!!.events.flatMap { it.blocks }

    @Test
    fun aNewRoutineIsNamedAfterNoneOfItsFamilysAndManagerTypesHaveThemToo() = runTest {
        val context = commandContext(animal, cat, game)
        val added = context.assertRoundTrip(Invocation(AddEvent, AddEvent.Input("Cat", EventType.ROUTINE))) { context.blockTypes!!.actorType("Cat")!!.events.last().routine }
        assertEquals("routine", added)
        val again = commandContext(animal.copy(events = listOf(EventDefinition(EventType.ROUTINE, routine = "routine"))), cat)
        Invocation(AddEvent, AddEvent.Input("Cat", EventType.ROUTINE)).apply(again)
        assertEquals("routine2", again.blockTypes!!.actorType("Cat")!!.events.last().routine)
        assertNull(Invocation(AddEvent, AddEvent.Input("Game", EventType.ROUTINE)).validate(context))
    }

    @Test
    fun aTypeHasOneRoutineOfANameWhichOnlyARoutineHas() = runTest {
        val context = commandContext(animal, cat)
        fun validate(type: EventType, routine: String) = Invocation(AddEvent, AddEvent.Input("Animal", type, routine = routine)).validate(context)
        assertEquals(Rejection(CommandProblem.ROUTINE_NAME_TAKEN, "patrol", "Animal"), validate(EventType.ROUTINE, "patrol"))
        assertNull(Invocation(AddEvent, AddEvent.Input("Cat", EventType.ROUTINE, routine = "patrol")).validate(context), "A child's routine replaces its parent's.")
        assertEquals(Rejection(NameProblem.ROUTINE_FIRST_CHARACTER), validate(EventType.ROUTINE, "Patrol"))
        assertEquals(Rejection(PlacementProblem.ROUTINE_NOT_ALLOWED), validate(EventType.EVERY_FRAME, "patrol"))
        val unnamed = commandContext(ActorTypeDefinition("Guard", events = listOf(EventDefinition(EventType.ROUTINE))))
        assertEquals(listOf(PlacementProblem.ROUTINE_MISSING.english), unnamed.projectMistakes().map { it.reason })
    }

    @Test
    fun aBlockNamesARoutineOfItsFamilyOrNoneButNeverOneOfEachCallingType() = runTest {
        val context = commandContext(animal, cat)
        fun validate(block: BlockDefinition, type: String = "Cat") = Invocation(AddBlock, AddBlock.Input(type, 0, block)).validate(context)
        assertNull(validate(RoutineBlock.StartRoutine("patrol")))
        assertNull(validate(RoutineBlock.StopRoutine()), "One not chosen yet is a comment.")
        assertEquals(LookupProblem.ROUTINE_UNKNOWN_SIMILAR, validate(RoutineBlock.StartRoutine("patrl"))?.reason)
        assertEquals(LookupProblem.ROUTINE_UNKNOWN, validate(RoutineBlock.StartRoutine("sleep"))?.reason)
        val shared = commandContext(animal).also { it.blockTypes!!.putProjectBlock(EventDefinition(EventType.CUSTOM_BLOCK, name = "spin")) }
        assertEquals(Rejection(CommandProblem.PROJECT_BLOCK_ROUTINE), Invocation(AddBlock, AddBlock.Input(ProjectCustomBlocks.TYPE_NAME, 0, RoutineBlock.StartRoutine("patrol"))).validate(shared))
    }

    @Test
    fun renamingARoutineRenamesItThroughItsFamilyItsBlocksAndTheKotlinUsingIt() = runTest {
        val context = commandContext(animal, cat)
        context.assertRoundTrip(Invocation(RenameRoutine, RenameRoutine.Input("Cat", "patrol", "wander"))) { context.blockTypes!!.actorTypes.value }
        assertEquals("wander", context.blockTypes!!.actorType("Animal")!!.events.single().routine)
        assertEquals(
            listOf(RoutineBlock.StartRoutine("wander"), RoutineBlock.StopRoutine("wander"), BlockDefinition.Kotlin("if (_runWanderRoutineStep == -1) println()")),
            context.blocksOf("Cat"),
        )
        assertEquals(LookupProblem.ROUTINE_UNKNOWN, Invocation(RenameRoutine, RenameRoutine.Input("Cat", "sleep", "nap")).validate(context)?.reason)
        val two = commandContext(animal.copy(events = listOf(patrol, EventDefinition(EventType.ROUTINE, routine = "nap"))), cat)
        assertEquals(Rejection(CommandProblem.ROUTINE_NAME_TAKEN, "nap", "Cat"), Invocation(RenameRoutine, RenameRoutine.Input("Cat", "patrol", "nap")).validate(two))
    }

    @Test
    fun removingTheLastEventOfARoutineLeavesTheBlocksNamingItWithoutOne() = runTest {
        val context = commandContext(animal, cat)
        context.assertRoundTrip(Invocation(RemoveEvent, RemoveEvent.Input("Animal", 0))) { context.blockTypes!!.actorTypes.value }
        assertEquals(listOf(RoutineBlock.StartRoutine(""), RoutineBlock.StopRoutine("")), context.blocksOf("Cat").filterIsInstance<RoutineBlock>())
        val overridden = commandContext(animal, cat.copy(events = listOf(startsPatrol, patrol)))
        Invocation(RemoveEvent, RemoveEvent.Input("Animal", 0)).apply(overridden)
        assertEquals(listOf(RoutineBlock.StartRoutine("patrol"), RoutineBlock.StopRoutine("patrol")), overridden.blocksOf("Cat").filterIsInstance<RoutineBlock>(), "The child's routine is still there.")
    }

    @Test
    fun aBlockStartsTheRoutinesOfItsLineButNeverOneOnlyASiblingHas() = runTest {
        val dog = ActorTypeDefinition("Dog", parent = "Animal", events = listOf(EventDefinition(EventType.EVERY_FRAME)))
        val context = commandContext(animal, cat.copy(events = listOf(EventDefinition(EventType.ROUTINE, routine = "scout"))), dog)
        fun validate(type: String) = Invocation(AddBlock, AddBlock.Input(type, 0, RoutineBlock.StartRoutine("scout"))).validate(context)
        assertNull(validate("Cat"))
        assertNull(validate("Animal"), "A parent's Block starts it on the child's Actors.")
        assertEquals(LookupProblem.ROUTINE_UNKNOWN, validate("Dog")?.reason, "No Dog has it.")
        assertNull(Invocation(AddBlock, AddBlock.Input("Dog", 0, RoutineBlock.StartRoutine("patrol"))).validate(context), "Its parent's routine runs on its Actors.")
    }

    @Test
    fun renamingARoutineReachesATypeWhoseKotlinAloneUsesIt() = runTest {
        val elite = ActorTypeDefinition("Elite", parent = "Animal", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("if (_runPatrolRoutineStep == -1) runPatrolRoutine(0)")))))
        val context = commandContext(animal, elite)
        Invocation(RenameRoutine, RenameRoutine.Input("Animal", "patrol", "scout")).apply(context)
        assertEquals(listOf(BlockDefinition.Kotlin("if (_runScoutRoutineStep == -1) runScoutRoutine(0)")), context.blocksOf("Elite"))
    }

    @Test
    fun deletingTheOnlyTypeWithARoutineLeavesTheBlocksNamingItWithoutOneAndMovingItIsRefused() = runTest {
        val scout = cat.copy(events = listOf(EventDefinition(EventType.ROUTINE, routine = "scout")))
        val startsScout = animal.copy(events = listOf(patrol, EventDefinition(EventType.EVERY_FRAME, blocks = listOf(RoutineBlock.StartRoutine("scout"), RoutineBlock.StartRoutine("patrol")))))
        fun CommandContext.routineBlocks() = blocksOf("Animal").filterIsInstance<RoutineBlock>()
        val deleting = commandContext(startsScout, scout)
        deleting.assertRoundTrip(Invocation(DeleteActorType, DeleteActorType.Input("Cat"))) { deleting.blockTypes!!.types.value }
        assertEquals(listOf(RoutineBlock.StartRoutine(""), RoutineBlock.StartRoutine("patrol")), deleting.routineBlocks())
        val moving = commandContext(startsScout, scout, ActorTypeDefinition("Plant"))
        assertEquals(Rejection(LookupProblem.ROUTINE_UNKNOWN, "Animal", "scout"), Invocation(SetParent, SetParent.Input("Cat", "Plant")).validate(moving))
    }

    @Test
    fun aRoutineEventWhoseNameIsntOneOrIsMissingIsGivenOneWithoutTouchingTheBlocksNamingNone() = runTest {
        listOf("Not a name", null).forEach { stored ->
            val unchosen = RoutineBlock.StopRoutine()
            val context = commandContext(ActorTypeDefinition("Guard", events = listOf(EventDefinition(EventType.ROUTINE, routine = stored), EventDefinition(EventType.EVERY_FRAME, blocks = listOf(unchosen)))))
            context.assertRoundTrip(Invocation(RenameRoutine, RenameRoutine.Input("Guard", stored.orEmpty(), "patrol"))) { context.blockTypes!!.types.value }
            assertEquals("patrol", context.blockTypes!!["Guard"]!!.events[0].routine)
            assertEquals(listOf(unchosen), context.blocksOf("Guard"), "A Block naming none stays so.")
        }
    }
}
