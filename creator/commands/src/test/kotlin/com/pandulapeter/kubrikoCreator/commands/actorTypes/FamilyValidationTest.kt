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
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.context.projectMistakes
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * What a family doesn't agree on already, as a file edited by hand may leave it, and the changes of its types.
 */
class FamilyValidationTest {
    private val explode = EventDefinition(EventType.CUSTOM_BLOCK, name = "explode")
    private val explodeStrongly = explode.copy(parameters = listOf(PropertyDefinition.Number("strength")))
    private val animal = ActorTypeDefinition(name = "Animal", states = listOf("idle", "fleeing"))
    private val cat = ActorTypeDefinition(name = "Cat", parent = "Animal", events = listOf(explode))
    private val dog = ActorTypeDefinition(name = "Dog", parent = "Animal", events = listOf(explodeStrongly))

    @Test
    fun aMistakeToldWithTheNameOfANewTypeIsStillTheOneThatWasThere() = runTest {
        val context = commandContext(animal, cat, dog)
        assertEquals(listOf(CommandProblem.CUSTOM_BLOCK_SIGNATURE_IN_FAMILY to ".kubriko/actors/Dog.json"), context.projectMistakes().map { it.problem to it.path })
        assertNull(CreateActorType.validate(context, ActorTypeDefinition(name = "Ape", parent = "Animal", events = listOf(explode))))
        assertEquals(
            Rejection(CommandProblem.CUSTOM_BLOCK_SIGNATURE_IN_FAMILY, "Cat", "explode"),
            CreateActorType.validate(context, ActorTypeDefinition(name = "Eel", parent = "Animal", events = listOf(explodeStrongly))),
        )
    }

    @Test
    fun aSecondMistakeOfAKindATypeAlreadyMakesIsRefused() = runTest {
        listOf(
            listOf("idle", "iDle", "fLeeing"),
            listOf("iDle", "idle", "fLeeing"),
        ).forEach { states ->
            val context = commandContext(animal, ActorTypeDefinition(name = "Lion", states = states))
            assertEquals(Rejection(CommandProblem.STATE_SPELLED_TWICE, "fleeing", "fLeeing"), SetParent.validate(context, SetParent.Input("Lion", "Animal")), "$states")
        }
    }

    @Test
    fun aStateActorsStartInThatCarriesOneAlreadyStopsNoOtherChange() = runTest {
        val guard = ActorTypeDefinition(name = "Guard", states = listOf("chasing", "idle", "resting"), carriedActors = listOf(CarriedActor(state = "chasing", actorType = "Animal")))
        val context = commandContext(animal, guard, ActorTypeDefinition(name = "Soldier", parent = "Guard"))
        assertEquals(listOf<Any?>(CommandProblem.STATE_CARRYING_FIRST), context.projectMistakes().map { it.problem })
        listOf(
            Invocation(MoveState, MoveState.Input("Guard", "resting", 1)),
            Invocation(MoveState, MoveState.Input("Guard", "chasing", 2)),
            Invocation(RemoveState, RemoveState.Input("Guard", "resting")),
            Invocation(DeleteState, DeleteState.Input("Guard", "resting")),
            Invocation(SetCarriedActor, SetCarriedActor.Input("Guard", "resting", "guarded", "Animal")),
            Invocation(AddEvent, AddEvent.Input("Soldier", EventType.CUSTOM_BLOCK, name = "salute")),
            Invocation(SetParent, SetParent.Input("Animal", "Guard")),
        ).forEach { change -> assertNull(change.validate(context), "$change") }
    }

    @Test
    fun aTypeIsPutBackIntoAFamilyItDoesNotAgreeWith() = runTest {
        val context = commandContext(animal.copy(events = listOf(explode)), dog)
        assertNull(SetParent.validate(context, SetParent.Input("Dog", null)))
        SetParent.apply(context, SetParent.Input("Dog", null))
        val back = Invocation(SetParent, SetParent.Input("Dog", "Animal"))
        assertEquals(Rejection(CommandProblem.CUSTOM_BLOCK_SIGNATURE_IN_FAMILY, "Animal", "explode"), back.validate(context))
        assertNull(back.copy(isRestoring = true).validate(context))
    }
}
