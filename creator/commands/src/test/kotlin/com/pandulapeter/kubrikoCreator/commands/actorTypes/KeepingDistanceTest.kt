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
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * The Follow, Keep away, Wander, Turn towards, Patrol, and Slow to a stop Blocks: where they can be, the distance (and a wander's pause)
 * they take beside their places and speed, and what renaming or deleting the Actor type a place is does to them.
 */
class KeepingDistanceTest {
    private val goblin = ActorTypeDefinition(name = "Goblin")
    private val villager = ActorTypeDefinition(
        name = "Villager",
        states = listOf("idle"),
        events = listOf(
            EventDefinition(EventType.STATE_ROUTINE, state = "idle", blocks = listOf(MovingBlock.Follow(PlaceValue.Nearest("Goblin")), MovingBlock.KeepAway(PlaceValue.Nearest("Goblin")), MovingBlock.Wander(PlaceValue.Nearest("Goblin")), MovingBlock.Patrol(listOf(PlaceValue.Start, PlaceValue.Nearest("Goblin"))))),
            EventDefinition(EventType.EVERY_FRAME),
        ),
    )

    private fun TestScope.validate(block: BlockDefinition, eventIndex: Int = 0) =
        Invocation(AddBlock, AddBlock.Input("Villager", eventIndex, block, 0)).validate(commandContext(goblin, villager))

    @Test
    fun theyKeepADistanceOnlyInARoutineAndFromTheOtherActorOnlyWhereThereIsOne() = runTest {
        listOf(MovingBlock.Follow(), MovingBlock.KeepAway(PlaceValue.Start), MovingBlock.Follow(PlaceValue.Point()), MovingBlock.Wander(), MovingBlock.TurnTowards(), MovingBlock.Patrol(), MovingBlock.SlowToStop()).forEach { assertNull(validate(it), "$it") }
        assertEquals(Rejection(PlacementProblem.PLACE_OTHER_WITHOUT_OTHER), validate(MovingBlock.KeepAway(PlaceValue.Other)))
        assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_OUTSIDE_ROUTINE), validate(MovingBlock.Follow(), eventIndex = 1))
        assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_OUTSIDE_ROUTINE), validate(MovingBlock.Wander(), eventIndex = 1))
        assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_OUTSIDE_ROUTINE), validate(MovingBlock.TurnTowards(), eventIndex = 1))
        assertEquals(Rejection(PlacementProblem.PLACE_OTHER_WITHOUT_OTHER), validate(MovingBlock.TurnTowards(PlaceValue.Other)))
        assertEquals(Rejection(PlacementProblem.PLACE_OTHER_WITHOUT_OTHER), validate(MovingBlock.Patrol(listOf(PlaceValue.Start, PlaceValue.Other))))
    }

    @Test
    fun theDistanceIsNoEdgeAndNeverNegative() = runTest {
        assertNull(validate(MovingBlock.Follow(distance = NumberValue.Fixed(0f))))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), validate(MovingBlock.Follow(distance = NumberValue.Fixed(-1f))))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), validate(MovingBlock.KeepAway(distance = NumberValue.Fixed(Float.NaN))))
        assertEquals(Rejection(CommandProblem.NUMBER_EDGE_NOT_TAKEN), validate(MovingBlock.KeepAway(distance = NumberValue.Edge(SceneEdge.LEFT))))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), validate(MovingBlock.KeepAway(speed = NumberValue.Fixed(-1f))))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), validate(MovingBlock.Wander(distance = NumberValue.Fixed(-1f))))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), validate(MovingBlock.Wander(pauseSeconds = NumberValue.Fixed(-1f))))
        assertEquals(Rejection(CommandProblem.NUMBER_EDGE_NOT_TAKEN), validate(MovingBlock.Wander(pauseSeconds = NumberValue.Edge(SceneEdge.TOP))))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), validate(MovingBlock.TurnTowards(speed = NumberValue.Fixed(-1f))))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), validate(MovingBlock.SlowToStop(NumberValue.Fixed(-1f))))
        assertEquals(Rejection(CommandProblem.NUMBER_EDGE_NOT_TAKEN), validate(MovingBlock.SlowToStop(NumberValue.Edge(SceneEdge.LEFT))))
        assertEquals(Rejection(PlacementProblem.BLOCK_TAKES_TIME_OUTSIDE_ROUTINE), validate(MovingBlock.SlowToStop(), eventIndex = 1))
        assertEquals(Rejection(CommandProblem.NUMBER_EDGE_ACROSS), validate(MovingBlock.Patrol(listOf(PlaceValue.Start, PlaceValue.Point(NumberValue.Edge(SceneEdge.TOP))))))
        assertEquals(Rejection(CommandProblem.NUMBER_INVALID), validate(MovingBlock.Patrol(listOf(PlaceValue.Point(y = NumberValue.Fixed(Float.NaN))))))
    }

    @Test
    fun renamingTheTypeFollowsAndDeletingItLeavesThePlaceUnchosen() = runTest {
        val context = commandContext(goblin, villager)
        fun blocks() = context.blockTypes!!.actorType("Villager")!!.events.first().blocks
        assertEquals(
            listOf(MovingBlock.Follow(PlaceValue.Nearest("Orc")), MovingBlock.KeepAway(PlaceValue.Nearest("Orc")), MovingBlock.Wander(PlaceValue.Nearest("Orc")), MovingBlock.Patrol(listOf(PlaceValue.Start, PlaceValue.Nearest("Orc")))),
            context.assertRoundTrip(Invocation(RenameActorType, RenameActorType.Input("Goblin", "Orc")), ::blocks),
        )
        assertEquals(
            listOf(MovingBlock.Follow(PlaceValue.Nearest()), MovingBlock.KeepAway(PlaceValue.Nearest()), MovingBlock.Wander(PlaceValue.Nearest()), MovingBlock.Patrol(listOf(PlaceValue.Start, PlaceValue.Nearest()))),
            context.assertRoundTrip(Invocation(DeleteActorType, DeleteActorType.Input("Orc")), ::blocks),
        )
    }
}
