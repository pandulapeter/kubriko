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
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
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
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The Walk to Block and the places it takes: where it can be, which numbers and places it takes, and what renaming or
 * deleting the Actor type whose nearest Actor is its place does to it.
 */
class WalkToTest {
    private val goblin = ActorTypeDefinition(name = "Goblin")
    private val villager = ActorTypeDefinition(
        name = "Villager",
        states = listOf("idle", "fleeing"),
        carriedActors = listOf(CarriedActor("fleeing", actorType = "Goblin")),
        events = listOf(
            EventDefinition(EventType.STATE_ROUTINE, state = "idle", blocks = listOf(MovingBlock.WalkTo(PlaceValue.Nearest("Goblin")), MovingBlock.WalkTo(PlaceValue.Nearest("Goblin")))),
            EventDefinition(EventType.STATE_ROUTINE, state = "fleeing"),
            EventDefinition(EventType.EVERY_FRAME),
        ),
    )

    private fun TestScope.validate(block: BlockDefinition, eventIndex: Int) =
        Invocation(AddBlock, AddBlock.Input("Villager", eventIndex, block, 0)).validate(commandContext(goblin, villager))

    @Test
    fun itWalksOnlyInARoutineAndToTheOtherActorOnlyWhereThereIsOne() = runTest {
        assertNull(validate(MovingBlock.WalkTo(), 0))
        assertNull(validate(MovingBlock.WalkTo(PlaceValue.Start), 0))
        assertNull(validate(MovingBlock.WalkTo(PlaceValue.Nearest()), 0), "A type not chosen yet is unfinished, not missing.")
        assertNull(validate(MovingBlock.WalkTo(PlaceValue.Other), 1), "The fleeing state carries a Goblin.")
        assertEquals(Rejection(PlacementProblem.PLACE_OTHER_WITHOUT_OTHER), validate(MovingBlock.WalkTo(PlaceValue.Other), 0))
        assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_OUTSIDE_ROUTINE), validate(MovingBlock.WalkTo(), 2))
        assertEquals(Rejection(LookupProblem.ACTOR_TYPE_MISSING, "Wolf"), validate(MovingBlock.WalkTo(PlaceValue.Nearest("Wolf")), 0))
    }

    @Test
    fun itsSpeedIsNoEdgeAndNeverNegativeWhileItsPointTakesEdgesAlongTheirAxes() = runTest {
        assertNull(validate(MovingBlock.WalkTo(PlaceValue.Point(NumberValue.Edge(SceneEdge.LEFT), NumberValue.Edge(SceneEdge.BOTTOM))), 0))
        assertEquals(Rejection(CommandProblem.NUMBER_EDGE_ACROSS), validate(MovingBlock.WalkTo(PlaceValue.Point(NumberValue.Edge(SceneEdge.TOP))), 0))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), validate(MovingBlock.WalkTo(speed = NumberValue.Fixed(-1f)), 0))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), validate(MovingBlock.WalkTo(PlaceValue.Point(NumberValue.Fixed(Float.NaN))), 0))
        assertEquals(Rejection(CommandProblem.NUMBER_EDGE_NOT_TAKEN), validate(MovingBlock.WalkTo(speed = NumberValue.Edge(SceneEdge.LEFT)), 0))
    }

    @Test
    fun renamingTheTypeFollowsAndDeletingItLeavesThePlaceUnchosen() = runTest {
        val context = commandContext(goblin, villager)
        assertEquals(
            listOf(0, 1).map { index -> Usage(UsagePlace.InModel(RelationPlace.Type("Villager", 0, index)), RelationKind.HEADS_FOR, RelationSubject.Type("Goblin"), UsageEffect.PLACE_TYPE_UNCHOSEN) },
            context.usagesOf(RelationSubject.Type("Goblin")).filter { it.kind == RelationKind.HEADS_FOR },
        )
        fun blocks() = context.blockTypes!!.actorType("Villager")!!.events.first().blocks
        assertEquals(
            List(2) { MovingBlock.WalkTo(PlaceValue.Nearest("Orc")) },
            context.assertRoundTrip(Invocation(RenameActorType, RenameActorType.Input("Goblin", "Orc")), ::blocks),
        )
        assertEquals(
            List(2) { MovingBlock.WalkTo(PlaceValue.Nearest()) },
            context.assertRoundTrip(Invocation(DeleteActorType, DeleteActorType.Input("Orc")), ::blocks),
        )
    }

    @Test
    fun walkingToATypeNoSceneHasIsAHealthFinding() {
        val findings = HealthChecks.of(listOf(goblin, villager), ProjectRelations(listOf(goblin, villager), emptyMap()), emptySet())
        assertEquals(1, findings.count { it.kind == HealthFinding.Kind.PLACE_OF_ABSENT_TYPE && it.detail == "Goblin" }, "$findings")
        assertTrue(findings.none { it.kind == HealthFinding.Kind.PLACE_OF_ABSENT_TYPE && it.detail != "Goblin" })
    }
}
