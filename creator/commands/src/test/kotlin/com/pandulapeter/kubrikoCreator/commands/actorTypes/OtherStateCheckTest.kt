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
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.usagesOf
import com.pandulapeter.kubrikoCreator.context.RelationKind
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.Usage
import com.pandulapeter.kubrikoCreator.context.UsageEffect
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.putProjectBlock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The inState condition checking the other Actor's state, as one of an Actor type: where it can be, and what deleting the
 * state or the type does to it.
 */
class OtherStateCheckTest {
    private val animal = ActorTypeDefinition(name = "Animal", states = listOf("idle", "fleeing"))
    private val dog = ActorTypeDefinition(name = "Dog", parent = "Animal", states = listOf("sitting"))
    private val stranger = ActorTypeDefinition(name = "Stranger", states = listOf("fleeing"))
    private val hunter = ActorTypeDefinition(
        name = "Hunter",
        states = listOf("fleeing"),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.WithActors("Animal"),
                    BlockDefinition.If(ConditionDefinition.Combined(listOf(ConditionDefinition.InState("fleeing", actorType = "Dog"), ConditionDefinition.InState("fleeing")), isAll = false)),
                    BlockDefinition.Log("Both"),
                    BlockDefinition.End,
                    BlockDefinition.If(ConditionDefinition.InState("fleeing", actorType = "Animal")),
                    BlockDefinition.Log("Away"),
                    BlockDefinition.End,
                    BlockDefinition.End,
                ),
            ),
        ),
    )

    private fun check(state: String, actorType: String) = BlockDefinition.If(ConditionDefinition.InState(state, actorType = actorType))

    @Test
    fun theOtherActorsStateIsCheckedOnlyWhereItCanBeOfTheTypeAndHaveTheState() = runTest {
        val context = commandContext(animal, dog, stranger, hunter)
        fun validate(block: BlockDefinition, index: Int) = Invocation(AddBlock, AddBlock.Input("Hunter", 0, block, index)).validate(context)
        assertEquals(Rejection(PlacementProblem.OTHER_STATE_WITHOUT_OTHER, "Dog"), validate(check("sitting", "Dog"), 0))
        assertEquals(Rejection(PlacementProblem.OTHER_STATE_OF_OTHER_TYPE, "Stranger", "Animal"), validate(check("fleeing", "Stranger"), 1))
        assertEquals(Rejection(LookupProblem.STATE_UNKNOWN, "Animal", "sitting"), validate(check("sitting", "Animal"), 1))
        assertEquals(Rejection(LookupProblem.ACTOR_TYPE_MISSING, "Wolf"), validate(check("idle", "Wolf"), 1))
        assertNull(validate(check("sitting", "Dog"), 1), "The other Actor may be a Dog, whose line has the state.")
        assertNull(validate(check("", "Dog"), 1), "A state not chosen yet is unfinished, not wrong.")
    }

    @Test
    fun aStatesUsagesReachTheChecksOfItInEveryTypeButNotAStateOfTheSameNameOfAnother() = runTest {
        val context = commandContext(animal, dog, stranger, hunter)
        val subject = RelationSubject.State("Animal", "fleeing")
        fun usage(blockIndex: Int, effect: UsageEffect, blocksInside: Int = 0) =
            Usage(UsagePlace.InModel(RelationPlace.Type("Hunter", 0, blockIndex)), RelationKind.USES_STATE, subject, effect, blocksInside = blocksInside)
        assertEquals(setOf(usage(1, UsageEffect.CONDITION_DROPPED), usage(4, UsageEffect.SECTION_REMOVED, blocksInside = 2)), context.usagesOf(subject).toSet())
        assertEquals(emptyList(), context.usagesOf(RelationSubject.State("Stranger", "fleeing")))
    }

    @Test
    fun deletingAStateDropsTheChecksOfItOnTheOtherActorAndIsUndoneExactly() = runTest {
        val context = commandContext(animal, dog, stranger, hunter)
        val after = context.assertRoundTrip(Invocation(DeleteState, DeleteState.Input("Animal", "fleeing"))) { context.blockTypes!!.actorType("Hunter")!!.events.single().blocks }
        assertEquals(
            listOf(
                BlockDefinition.WithActors("Animal"),
                BlockDefinition.If(ConditionDefinition.Combined(listOf(ConditionDefinition.InState("fleeing")), isAll = false)),
                BlockDefinition.Log("Both"),
                BlockDefinition.End,
                BlockDefinition.End,
            ),
            after,
        )
    }

    @Test
    fun undoingARenameLeavesAloneACheckThatNamedTheNewNameBefore() = runTest {
        val dangling = ActorTypeDefinition(
            name = "Tracker",
            events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.WithActors("Dog"), check("running", "Dog"), BlockDefinition.End, BlockDefinition.End))),
        )
        val context = commandContext(animal, dog, stranger, hunter, dangling)
        assertEquals(
            setOf(CommandTarget.BlockType("Animal"), CommandTarget.BlockType("Hunter")),
            RenameState.targets(context, RenameState.Input("Animal", "fleeing", "running")),
            "The types the rename changes, the other Actor's checks of the state included.",
        )
        val after = context.assertRoundTrip(Invocation(RenameState, RenameState.Input("Animal", "fleeing", "running"))) { context.blockTypes!!.types.value }
        assertEquals(dangling, after.single { it.name == "Tracker" })
    }

    @Test
    @OptIn(EditorMutation::class)
    fun renamingAStateReachesTheChecksOfItInTheSharedCustomBlocks() = runTest {
        val context = commandContext(animal, dog, stranger)
        fun checksIn(state: String) = listOf(BlockDefinition.WithActors("Dog"), check(state, "Dog"), BlockDefinition.End, BlockDefinition.End)
        context.blockTypes!!.putProjectBlock(EventDefinition(EventType.CUSTOM_BLOCK, name = "flee", blocks = checksIn("fleeing")))
        assertEquals(
            setOf(CommandTarget.BlockType("Animal"), CommandTarget.BlockType(ProjectCustomBlocks.TYPE_NAME)),
            RenameState.targets(context, RenameState.Input("Animal", "fleeing", "running")),
        )
        val renamed = context.assertRoundTrip(Invocation(RenameState, RenameState.Input("Animal", "fleeing", "running"))) { context.blockTypes.projectBlocks.value.single().blocks }
        assertEquals(checksIn("running"), renamed)
    }

    @Test
    fun deletingTheTypeCheckedDropsTheCheckAndRenamingItFollows() = runTest {
        val context = commandContext(animal, dog, stranger, hunter)
        assertEquals(
            listOf(Usage(UsagePlace.InModel(RelationPlace.Type("Hunter", 0, 1)), RelationKind.CHECKS_STATE_OF, RelationSubject.Type("Dog"), UsageEffect.CONDITION_DROPPED)),
            context.usagesOf(RelationSubject.Type("Dog")),
        )
        val renamed = context.assertRoundTrip(Invocation(RenameActorType, RenameActorType.Input("Dog", "Hound"))) { context.blockTypes!!.actorType("Hunter")!!.events.single().blocks[1] }
        assertEquals(BlockDefinition.If(ConditionDefinition.Combined(listOf(ConditionDefinition.InState("fleeing", actorType = "Hound"), ConditionDefinition.InState("fleeing")), isAll = false)), renamed)
        val deleted = context.assertRoundTrip(Invocation(DeleteActorType, DeleteActorType.Input("Hound"))) { context.blockTypes!!.actorType("Hunter")!!.events.single().blocks[1] }
        assertEquals(BlockDefinition.If(ConditionDefinition.Combined(listOf(ConditionDefinition.InState("fleeing")), isAll = false)), deleted)
    }
}
