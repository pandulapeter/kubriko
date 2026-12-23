/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import kotlin.test.Test
import kotlin.test.assertEquals

class EndlessStatesTest {

    @Test
    fun statesSwitchingToEachOtherAsTheyStartAreOneRound() {
        val dog = type("Dog", started("idle", switchTo("chase")), started("chase", BlockDefinition.Stop(), switchTo("idle")))
        assertEquals(listOf(listOf("idle", "chase", "idle")), roundsOf(dog))
    }

    @Test
    fun aRoundIsFoundPastStatesThatOnlyLeadToIt() {
        val dog = type("Dog", started("idle", switchTo("chase")), started("chase", switchTo("rest")), started("rest", switchTo("chase")))
        assertEquals(listOf(listOf("chase", "rest", "chase")), roundsOf(dog))
    }

    @Test
    fun statesThatStopSomewhereAreNone() {
        assertEquals(emptyList(), roundsOf(type("Dog", started("idle", switchTo("chase")), started("chase", switchTo("rest")))))
        assertEquals(emptyList(), roundsOf(type("Dog", started("idle", switchTo("idle")))))
    }

    @Test
    fun whateverMayEndItIsNone() {
        val back = started("chase", switchTo("idle"))
        listOf(
            started("idle", BlockDefinition.If(), switchTo("chase"), BlockDefinition.End),
            started("idle", BlockDefinition.If(), switchTo("rest"), BlockDefinition.End, switchTo("chase")),
            started("idle", BlockDefinition.If(), BlockDefinition.RemoveSelf, BlockDefinition.End, switchTo("chase")),
            started("idle", switchTo("chase"), switchTo("rest")),
            started("idle", BlockDefinition.CallBlock("bark"), switchTo("chase")),
            started("idle", BlockDefinition.SendEvent("Bark"), switchTo("chase")),
            started("idle", BlockDefinition.Kotlin("isRemoved = true"), switchTo("chase")),
        ).forEach { assertEquals(emptyList(), roundsOf(type("Dog", it, back)), "$it") }
        val ended = EventDefinition(EventType.STATE_ENDED, state = "idle", blocks = listOf(switchTo("rest")))
        assertEquals(emptyList(), roundsOf(type("Dog", started("idle", switchTo("chase")), back, ended)))
    }

    @Test
    fun aSwitchToAStateThatNeedsAnActorIsNone() {
        val dog = type("Dog", started("idle", switchTo("chase")), started("chase", switchTo("idle")))
        assertEquals(emptyList(), roundsOf(dog.copy(carriedActors = listOf(CarriedActor("chase", actorType = "Dog")))))
    }

    @Test
    fun aChildHasOnlyTheRoundsItsOwnEventsMake() {
        val animal = type("Animal", started("idle", switchTo("chase")), started("chase", switchTo("idle")))
        val dog = ActorTypeDefinition("Dog", parent = "Animal")
        val cat = ActorTypeDefinition("Cat", parent = "Animal", events = listOf(started("chase", BlockDefinition.RunParentEvent)))
        val fish = ActorTypeDefinition("Fish", parent = "Animal", events = listOf(started("chase", switchTo("rest")), started("rest", switchTo("idle"))))
        val endless = EndlessStates(ActorTypeFamily(listOf(animal, dog, cat, fish)))
        assertEquals(listOf(listOf("idle", "chase", "idle")), endless.of("Animal"))
        assertEquals(emptyList(), endless.of("Dog"))
        assertEquals(emptyList(), endless.of("Cat"))
        assertEquals(listOf(listOf("idle", "chase", "rest", "idle")), endless.of("Fish"))
    }

    private fun roundsOf(type: ActorTypeDefinition) = EndlessStates(ActorTypeFamily(listOf(type))).of(type.name)

    private fun type(name: String, vararg events: EventDefinition) = ActorTypeDefinition(name, states = listOf("idle", "chase", "rest"), events = events.toList())

    private fun started(state: String, vararg blocks: BlockDefinition) = EventDefinition(EventType.STATE_STARTED, state = state, blocks = blocks.toList())

    private fun switchTo(state: String) = BlockDefinition.SwitchState(state)
}
