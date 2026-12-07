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
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.Usage
import com.pandulapeter.kubrikoCreator.context.UsageEffect
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The numbers an Actor senses of the Actors around it and the condition comparing two numbers: where they can be, and what
 * renaming or deleting the Actor type they sense does to them.
 */
class SensingValueTest {
    private val goblin = ActorTypeDefinition(name = "Goblin")
    private val guard = ActorTypeDefinition(
        name = "Guard",
        properties = listOf(PropertyDefinition.Number("alarm")),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.Compare(NumberValue.ActorsWithin("Goblin", NumberValue.Fixed(300f)), Comparison.GREATER, NumberValue.Fixed(2f))),
                    BlockDefinition.SetNumber("alarm", NumberValue.DistanceTo("Goblin")),
                    BlockDefinition.End,
                ),
            ),
        ),
    )
    private val game = ManagerTypeDefinition(name = "Game", properties = listOf(PropertyDefinition.Number("alarm")), events = listOf(EventDefinition(EventType.EVERY_FRAME)))

    @Test
    fun onlyAnActorSensesAndOnlyWhereWhatItSensesIsThere() = runTest {
        val context = commandContext(goblin, guard, game)
        fun validate(type: String, value: NumberValue, index: Int = 0) =
            Invocation(AddBlock, AddBlock.Input(type, 0, BlockDefinition.SetNumber("alarm", value), index)).validate(context)
        assertNull(validate("Guard", NumberValue.DirectionTo("Goblin")))
        assertNull(validate("Guard", NumberValue.DistanceTo("")), "A type not chosen yet is unfinished, not missing.")
        assertEquals(Rejection(PlacementProblem.SENSING_OTHER_WITHOUT_OTHER), validate("Guard", NumberValue.DistanceTo()))
        assertEquals(Rejection(LookupProblem.ACTOR_TYPE_MISSING, "Wolf"), validate("Guard", NumberValue.ActorsWithin("Wolf")))
        assertEquals(Rejection(CommandProblem.NUMBER_EDGE_NOT_TAKEN), validate("Guard", NumberValue.ActorsWithin("Goblin", NumberValue.Edge(SceneEdge.LEFT))))
        assertEquals(Rejection(PlacementProblem.SENSING_IN_MANAGER_TYPE), validate("Game", NumberValue.DistanceTo("Goblin")))
        val colliding = guard.copy(events = listOf(EventDefinition(EventType.COLLISION, otherActorType = "Goblin")))
        val collidingContext = commandContext(goblin, colliding)
        assertNull(
            Invocation(AddBlock, AddBlock.Input("Guard", 0, BlockDefinition.SetNumber("alarm", NumberValue.DirectionTo()), 0)).validate(collidingContext),
            "The other Actor is there in a collision Event.",
        )
    }

    @Test
    fun renamingTheSensedTypeFollowsAndDeletingItLeavesTheValuesUnchosen() = runTest {
        val context = commandContext(goblin, guard)
        assertEquals(
            listOf(0, 1).map { index -> Usage(UsagePlace.InModel(RelationPlace.Type("Guard", 0, index)), RelationKind.SENSES, RelationSubject.Type("Goblin"), UsageEffect.SENSED_TYPE_UNCHOSEN) },
            context.usagesOf(RelationSubject.Type("Goblin")),
        )
        fun blocks() = context.blockTypes!!.actorType("Guard")!!.events.single().blocks.take(2)
        assertEquals(
            listOf(
                BlockDefinition.If(ConditionDefinition.Compare(NumberValue.ActorsWithin("Orc", NumberValue.Fixed(300f)), Comparison.GREATER, NumberValue.Fixed(2f))),
                BlockDefinition.SetNumber("alarm", NumberValue.DistanceTo("Orc")),
            ),
            context.assertRoundTrip(Invocation(RenameActorType, RenameActorType.Input("Goblin", "Orc")), ::blocks),
        )
        assertEquals(
            listOf(
                BlockDefinition.If(ConditionDefinition.Compare(NumberValue.ActorsWithin("", NumberValue.Fixed(300f)), Comparison.GREATER, NumberValue.Fixed(2f))),
                BlockDefinition.SetNumber("alarm", NumberValue.DistanceTo("")),
            ),
            context.assertRoundTrip(Invocation(DeleteActorType, DeleteActorType.Input("Orc")), ::blocks),
        )
    }

    @Test
    fun sensingATypeNoSceneHasIsAHealthFinding() {
        val findings = HealthChecks.of(listOf(goblin, guard), ProjectRelations(listOf(goblin, guard), emptyMap()), emptySet())
        assertTrue(findings.any { it.kind == HealthFinding.Kind.SENSING_OF_ABSENT_TYPE && it.detail == "Goblin" }, "$findings")
    }
}
