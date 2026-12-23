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
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class InsertEventTest {
    private val everyFrame = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Log("tick")), locals = listOf(PropertyDefinition.Number("steps")))
    private val explode = EventDefinition(EventType.CUSTOM_BLOCK, name = "explode", description = "Boom.", sentence = "Explode with {power}", category = "effects", parameters = listOf(PropertyDefinition.Number("power")))
    private val patrol = EventDefinition(EventType.ROUTINE, routine = "patrol", blocks = listOf(BlockDefinition.Log("walk")))
    private val asleep = EventDefinition(EventType.STATE_ROUTINE, state = "asleep")
    private val ball = ActorTypeDefinition("Ball", states = listOf("awake", "asleep"), events = listOf(everyFrame, explode, patrol, asleep))
    private val game = ManagerTypeDefinition("Game")

    private fun CommandContext.eventsOf(type: String) = blockTypes!!.get(type)!!.events

    private suspend fun CommandContext.inserted(type: String, index: Int, event: EventDefinition) =
        assertRoundTrip(Invocation(InsertEvent, InsertEvent.Input(type, index, event))) { eventsOf(type) }[index]

    private fun CommandContext.rejectionOf(type: String, event: EventDefinition) = InsertEvent.validate(this, InsertEvent.Input(type, 0, event))

    @Test
    fun aCopyHasEverythingInTheEvent() = runTest {
        assertEquals(everyFrame, commandContext(ball).inserted("Ball", 1, everyFrame))
        assertEquals(explode.copy(name = "explode2"), commandContext(ball).inserted("Ball", 2, explode))
        assertEquals(patrol.copy(routine = "patrol2"), commandContext(ball).inserted("Ball", 3, patrol))
    }

    @Test
    fun aNameFreeInAnotherTypeIsKept() = runTest {
        assertEquals(explode, commandContext(ball, game).inserted("Game", 0, explode))
        assertEquals(patrol, commandContext(ball, ActorTypeDefinition("Brick")).inserted("Brick", 0, patrol))
    }

    @Test
    fun theRoutineOfAStateIsCopiedToAStateWithoutOne() = runTest {
        val context = commandContext(ball)
        assertEquals(asleep.copy(state = "awake"), context.inserted("Ball", 4, asleep))
        InsertEvent.apply(context, InsertEvent.Input("Ball", 4, asleep))
        assertEquals(Rejection(CommandProblem.ROUTINE_TAKEN, "asleep", "Ball"), context.rejectionOf("Ball", asleep))
    }

    @Test
    fun whatTheTypeCannotHaveIsRefused() = runTest {
        val context = commandContext(ball.copy(properties = listOf(PropertyDefinition.Number("steps"))), game)
        assertEquals(Rejection(CommandProblem.LOCAL_IS_PROPERTY, "Ball", "steps"), context.rejectionOf("Ball", everyFrame))
        assertEquals(Rejection(PlacementProblem.EVENT_STATE_ROUTINE_IN_MANAGER_TYPE), context.rejectionOf("Game", asleep))
        assertEquals(Rejection(PlacementProblem.KEY_NOT_ALLOWED), context.rejectionOf("Game", EventDefinition(EventType.EVERY_FRAME, key = KeyChoice.SPACE)))
        assertEquals(Rejection(CommandProblem.KOTLIN_BODY_NOT_COPIED, "explode"), context.rejectionOf("Game", explode.copy(kotlinBody = true)))
    }

    @Test
    fun aLocalValueNamedLikeAPropertyOfAChildIsRefused() = runTest {
        val context = commandContext(ActorTypeDefinition("Animal"), ActorTypeDefinition("Cat", parent = "Animal", properties = listOf(PropertyDefinition.Number("steps"))))
        assertEquals(Rejection(CommandProblem.LOCAL_IS_PROPERTY, "Animal", "steps"), context.rejectionOf("Animal", everyFrame))
    }

    @Test
    fun aNameThatCannotBeOneIsReplaced() = runTest {
        assertEquals("doSomething", commandContext(game).inserted("Game", 0, explode.copy(name = "not a name")).name)
    }
}
