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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.usagesOf
import com.pandulapeter.kubrikoCreator.context.HealthChecks
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.ProjectRelations
import com.pandulapeter.kubrikoCreator.context.RelationKind
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.UsageEffect
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The condition telling whether an Actor can see an Actor of a type: where it can be, and what renaming or deleting the
 * type it looks for, or one whose Actors block its sight, does to it.
 */
class SightConditionTest {
    private val goblin = ActorTypeDefinition(name = "Goblin")
    private val wall = ActorTypeDefinition(name = "Wall")
    private val bush = ActorTypeDefinition(name = "Bush")
    private val sight = ConditionDefinition.CanSee("Goblin", angle = NumberValue.Fixed(90f), blockedBy = listOf("Wall", "Bush"))
    private val guard = ActorTypeDefinition(
        name = "Guard",
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(sight), BlockDefinition.RemoveSelf, BlockDefinition.End, BlockDefinition.RemoveSelf))),
    )
    private val game = ManagerTypeDefinition(name = "Game", events = listOf(EventDefinition(EventType.EVERY_FRAME)))

    private fun blocks(context: com.pandulapeter.kubrikoCreator.commands.CommandContext) = context.blockTypes!!.actorType("Guard")!!.events.single().blocks

    @Test
    fun onlyAnActorLooksAndOnlyForAndPastTypesThatExist() = runTest {
        val context = commandContext(goblin, wall, bush, guard, game)
        fun validate(type: String, condition: ConditionDefinition.CanSee) = Invocation(AddBlock, AddBlock.Input(type, 0, BlockDefinition.If(condition), 0)).validate(context)
        assertNull(validate("Guard", sight))
        assertNull(validate("Guard", ConditionDefinition.CanSee("")), "A type not chosen yet is unfinished, not missing.")
        assertEquals(Rejection(LookupProblem.ACTOR_TYPE_MISSING, "Wolf"), validate("Guard", ConditionDefinition.CanSee("Wolf")))
        assertEquals(Rejection(LookupProblem.ACTOR_TYPE_MISSING, "Tree"), validate("Guard", ConditionDefinition.CanSee("Goblin", blockedBy = listOf("Tree"))))
        assertEquals(Rejection(CommandProblem.NUMBER_EDGE_NOT_TAKEN), validate("Guard", ConditionDefinition.CanSee("Goblin", distance = NumberValue.Edge(SceneEdge.LEFT))))
        assertEquals(Rejection(CommandProblem.NUMBER_EDGE_NOT_TAKEN), validate("Guard", ConditionDefinition.CanSee("Goblin", facing = NumberValue.Edge(SceneEdge.TOP))))
        assertEquals(Rejection(PlacementProblem.CONDITION_NOT_ALLOWED), validate("Game", ConditionDefinition.CanSee("Goblin")))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), validate("Guard", ConditionDefinition.CanSee("Goblin", distance = NumberValue.Fixed(-10f))))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), validate("Guard", ConditionDefinition.CanSee("Goblin", angle = NumberValue.Fixed(-90f))))
        assertNull(validate("Guard", ConditionDefinition.CanSee("Goblin", facing = NumberValue.Fixed(-90f))), "Facing may turn either way.")
        val counting = Invocation(AddBlock, AddBlock.Input("Guard", 0, BlockDefinition.SetVelocity(x = NumberValue.ActorsWithin("Goblin", NumberValue.Fixed(-1f))), 0))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), counting.validate(context), "Nor is a negative distance counted within.")
    }

    @Test
    fun aDeletedPropertysNegativeStartingValueBecomesTheNearestOneTheConditionTakes() = runTest {
        val looking = ConditionDefinition.CanSee("Goblin", distance = NumberValue.Property("range"), angle = NumberValue.Property("range"))
        val watcher = guard.copy(
            properties = listOf(PropertyDefinition.Number("range", -50f)),
            events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(looking), BlockDefinition.End))),
        )
        val context = commandContext(goblin, wall, bush, watcher)
        val removed = context.assertRoundTrip(Invocation(RemoveProperty, RemoveProperty.Input("Guard", "range"))) { blocks(context).first() }
        assertEquals(BlockDefinition.If(looking.copy(distance = NumberValue.Fixed(0f), angle = NumberValue.Fixed(0f))), removed)
    }

    @Test
    fun renamingTheTypeItLooksForOrPastFollowsAndDeletingABlockingOneDropsItAlone() = runTest {
        val context = commandContext(goblin, wall, bush, guard)
        assertEquals(listOf(RelationKind.LOOKS_PAST to UsageEffect.SIGHT_BLOCKER_DROPPED), context.usagesOf(RelationSubject.Type("Wall")).map { it.kind to it.effect })
        val renamed = context.assertRoundTrip(Invocation(RenameActorType, RenameActorType.Input("Wall", "Fence"))) { blocks(context).first() }
        assertEquals(BlockDefinition.If(sight.copy(blockedBy = listOf("Fence", "Bush"))), renamed)
        assertEquals(BlockDefinition.If(sight.copy(actorType = "Orc", blockedBy = listOf("Fence", "Bush"))), context.assertRoundTrip(Invocation(RenameActorType, RenameActorType.Input("Goblin", "Orc"))) { blocks(context).first() })
        val deleted = context.assertRoundTrip(Invocation(DeleteActorType, DeleteActorType.Input("Fence"))) { blocks(context).first() }
        assertEquals(BlockDefinition.If(sight.copy(actorType = "Orc", blockedBy = listOf("Bush"))), deleted)
    }

    @Test
    fun deletingTheTypeItLooksForTakesTheIfBlockWithItsSection() = runTest {
        val context = commandContext(goblin, wall, bush, guard)
        assertEquals(listOf(RelationKind.LOOKS_FOR), context.usagesOf(RelationSubject.Type("Goblin")).map { it.kind })
        val left = context.assertRoundTrip(Invocation(DeleteActorType, DeleteActorType.Input("Goblin"))) { blocks(context) }
        assertEquals(listOf<BlockDefinition>(BlockDefinition.RemoveSelf), left)
    }

    @Test
    fun aConditionLookingForATypeTwiceRelatesToItOnce() {
        val twice = ConditionDefinition.Combined(
            listOf(ConditionDefinition.CanSee("Goblin"), ConditionDefinition.CanSee("Goblin", angle = NumberValue.Fixed(90f)), ConditionDefinition.Distance(ActorTypeValue.Fixed("Goblin")), ConditionDefinition.Distance(ActorTypeValue.Fixed("Goblin"))),
            isAll = false,
        )
        val watcher = guard.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(twice), BlockDefinition.End))))
        val relations = ProjectRelations(listOf(goblin, watcher), emptyMap()).all.filter { it.subject == RelationSubject.Type("Goblin") }
        assertEquals(listOf(RelationKind.MEASURES, RelationKind.LOOKS_FOR), relations.map { it.kind })
    }

    @Test
    fun lookingForATypeNoSceneHasIsAHealthFinding() {
        val types = listOf(goblin, wall, bush, guard)
        val findings = HealthChecks.of(types, ProjectRelations(types, emptyMap()), emptySet())
        assertTrue(findings.any { it.kind == HealthFinding.Kind.SIGHT_OF_ABSENT_TYPE && it.detail == "Goblin" }, "$findings")
    }
}
