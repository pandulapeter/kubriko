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
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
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
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CarriedActorCommandsTest {
    private val animal = ActorTypeDefinition(
        name = "Animal",
        states = listOf("idle", "fleeing"),
        events = listOf(EventDefinition(EventType.COLLISION, otherActorType = "Cat")),
    )
    private val dog = ActorTypeDefinition(name = "Dog", parent = "Animal", states = listOf("sitting"))
    private val cat = ActorTypeDefinition(name = "Cat")
    private val carryingAnimal = animal.copy(carriedActors = listOf(CarriedActor("fleeing", "scarer", "Cat")))

    @Test
    fun aStateCarriesAnActorKeptByTheTypeDeclaringItAndUndoTakesItAway() = runTest {
        val context = commandContext(animal, dog, cat)
        val after = context.assertRoundTrip(Invocation(SetCarriedActor, SetCarriedActor.Input("Dog", "fleeing", "scarer", "Cat"))) {
            context.blockTypes!!.actorTypes.value.associate { it.name to it.carriedActors }
        }
        assertEquals(mapOf("Animal" to listOf(CarriedActor("fleeing", "scarer", "Cat")), "Dog" to emptyList(), "Cat" to emptyList()), after)
    }

    @Test
    fun changingWhatAStateCarriesIsUndoneToWhatItCarriedBefore() = runTest {
        val context = commandContext(carryingAnimal, dog, cat)
        val after = context.assertRoundTrip(Invocation(SetCarriedActor, SetCarriedActor.Input("Animal", "fleeing", "chaser", "Dog"))) {
            context.blockTypes!!.actorType("Animal")!!.carriedActors
        }
        assertEquals(listOf(CarriedActor("fleeing", "chaser", "Dog")), after)
        val cleared = context.assertRoundTrip(Invocation(SetCarriedActor, SetCarriedActor.Input("Animal", "fleeing"))) { context.blockTypes!!.actorType("Animal")!!.carriedActors }
        assertEquals(emptyList(), cleared)
    }

    @Test
    fun theStateActorsStartInCantCarryOneAndTheNameAndTypeMustBeValid() = runTest {
        val context = commandContext(animal, dog, cat)
        assertEquals(Rejection(CommandProblem.STATE_CARRYING_FIRST, "idle", "Animal"), Invocation(SetCarriedActor, SetCarriedActor.Input("Dog", "idle", "scarer", "Cat")).validate(context))
        assertEquals(Rejection(NameProblem.CARRIED_ACTOR_FIRST_CHARACTER), Invocation(SetCarriedActor, SetCarriedActor.Input("Animal", "fleeing", "_scarer", "Cat")).validate(context))
        assertEquals(Rejection(NameProblem.CARRIED_ACTOR_CHARACTERS), Invocation(SetCarriedActor, SetCarriedActor.Input("Animal", "fleeing", "sca rer", "Cat")).validate(context))
        assertEquals(Rejection(LookupProblem.STATE_UNKNOWN, "Cat", "fleeing"), Invocation(SetCarriedActor, SetCarriedActor.Input("Cat", "fleeing", "scarer", "Dog")).validate(context))
        assertEquals("Mouse", Invocation(SetCarriedActor, SetCarriedActor.Input("Animal", "fleeing", "scarer", "Mouse")).validate(context)?.arguments?.firstOrNull())
    }

    @Test
    fun noChangeMakesACarryingStateTheOneActorsStartIn() = runTest {
        val context = commandContext(carryingAnimal, dog, cat)
        val refusal = Rejection(CommandProblem.STATE_CARRYING_FIRST, "fleeing", "Animal")
        assertEquals(refusal, Invocation(MoveState, MoveState.Input("Animal", "fleeing", 0)).validate(context))
        assertEquals(refusal, Invocation(DeleteState, DeleteState.Input("Animal", "idle")).validate(context))
        assertEquals(refusal, Invocation(RemoveState, RemoveState.Input("Animal", "idle")).validate(context))
        val lion = ActorTypeDefinition(name = "Lion", states = listOf("fleeing"))
        val withLion = commandContext(carryingAnimal, cat, lion)
        assertNull(Invocation(SetParent, SetParent.Input("Lion", "Animal")).validate(withLion), "Lion's Actors start in Animal's idle.")
        assertEquals(Rejection(CommandProblem.STATE_CARRYING_FIRST, "fleeing", "Lion"), Invocation(SetParent, SetParent.Input("Animal", "Lion")).validate(withLion))
    }

    @Test
    fun deletingACarryingStateIsUndoneWithWhatItCarried() = runTest {
        val context = commandContext(carryingAnimal, dog, cat)
        val after = context.assertRoundTrip(Invocation(DeleteState, DeleteState.Input("Animal", "fleeing"))) { context.blockTypes!!.actorType("Animal")!! }
        assertEquals(listOf("idle"), after.states)
        assertEquals(emptyList(), after.carriedActors)
    }

    @Test
    fun switchingToACarryingStateNeedsAnotherActorOfItsType() = runTest {
        val context = commandContext(carryingAnimal.copy(events = carryingAnimal.events + EventDefinition(EventType.EVERY_FRAME)), dog, cat)
        assertNull(Invocation(AddBlock, AddBlock.Input("Animal", 0, BlockDefinition.SwitchState("fleeing"))).validate(context), "A collision with a Cat hands it on.")
        assertEquals(
            Rejection(PlacementProblem.BLOCK_SWITCH_STATE_WITHOUT_CARRIED, "fleeing", "Cat"),
            Invocation(AddBlock, AddBlock.Input("Animal", 1, BlockDefinition.SwitchState("fleeing"))).validate(context),
        )
    }

    @Test
    fun deletingTheCarriedTypeLeavesTheStateCarryingNothing() = runTest {
        val context = commandContext(carryingAnimal, dog, cat)
        assertEquals(
            Usage(UsagePlace.InModel(RelationPlace.Type("Animal")), RelationKind.CARRIES, RelationSubject.Type("Cat"), UsageEffect.CARRIED_ACTOR_DROPPED),
            context.usagesOf(RelationSubject.Type("Cat")).single { it.kind == RelationKind.CARRIES },
        )
        val after = context.assertRoundTrip(Invocation(DeleteActorType, DeleteActorType.Input("Cat"))) { context.blockTypes!!.actorType("Animal")!!.carriedActors }
        assertEquals(emptyList(), after)
    }

    @Test
    fun undoBringsBackWhatEveryTypeOfTheFamilySaidItCarried() = runTest {
        val stale = dog.copy(carriedActors = listOf(CarriedActor("fleeing", "chaser", "Dog")))
        val context = commandContext(carryingAnimal, stale, cat)
        val after = context.assertRoundTrip(Invocation(SetCarriedActor, SetCarriedActor.Input("Dog", "fleeing", "hunter", "Dog"))) {
            context.blockTypes!!.actorTypes.value.associate { it.name to it.carriedActors }
        }
        assertEquals(mapOf("Animal" to listOf(CarriedActor("fleeing", "hunter", "Dog")), "Dog" to emptyList(), "Cat" to emptyList()), after)
    }
}
