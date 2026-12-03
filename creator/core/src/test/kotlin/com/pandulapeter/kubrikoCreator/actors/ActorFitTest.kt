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
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ActorFitTest {
    private val animal = ActorTypeDefinition("Animal")
    private val dog = ActorTypeDefinition("Dog", parent = "Animal")
    private val wall = ActorTypeDefinition("Wall")
    private val types = listOf(animal, dog, wall, ManagerTypeDefinition("Game"))

    private fun scope(type: String, other: OtherActor? = null) = BlockScope.of(types.first { it.name == type }, types).copy(otherActor = other)

    private fun word(kotlinType: String, hasDefault: Boolean = false) =
        KotlinWord("game.act", receiver = null, path = "Words.kt", parameters = listOf(KotlinWord.Parameter(PropertyDefinition.Actor("who"), kotlinType, hasDefault)), sentence = "Act")

    private fun fits(type: String, kotlinType: String, other: OtherActor? = null) = ActorValue.entries.map { scope(type, other).fitOf(it, kotlinType) }

    @Test
    fun anActorIsOfItsOwnClassAndThoseItExtends() {
        assertEquals(listOf(ActorFit.ALWAYS, ActorFit.NEVER), fits("Dog", "Dog"))
        assertEquals(listOf(ActorFit.ALWAYS, ActorFit.NEVER), fits("Dog", "AnimalBase"))
        assertEquals(listOf(ActorFit.NEVER, ActorFit.ALWAYS), fits("Wall", "AnimalBase", OtherActor("Dog")))
        assertEquals(listOf(ActorFit.NEVER, ActorFit.NEVER), fits("Dog", "Animal"))
    }

    @Test
    fun onlyTheRunningGameKnowsWhichOfAFamilyAnActorIs() {
        assertEquals(listOf(ActorFit.SOMETIMES, ActorFit.NEVER), fits("Animal", "Dog", OtherActor("Wall")))
        assertEquals(listOf(ActorFit.SOMETIMES, ActorFit.SOMETIMES), fits("Animal", "Animal", OtherActor("Animal")))
    }

    @Test
    fun anUnknownSenderMayBeAnything() {
        assertEquals(listOf(ActorFit.NEVER, ActorFit.SOMETIMES), fits("Wall", "Dog", OtherActor()))
        assertEquals(listOf(ActorFit.ALWAYS, ActorFit.SOMETIMES), fits("Wall", "Positionable", OtherActor()))
        assertEquals(listOf(ActorFit.ALWAYS, ActorFit.ALWAYS), fits("Wall", "Actor", OtherActor()))
    }

    @Test
    fun aCallGivesTheOtherActorFirstAndAManagerTypeHasNoOther() {
        assertEquals(listOf(ActorValue.OTHER, ActorValue.THIS), scope("Wall", OtherActor("Dog")).actorsFor(word("Positionable"), "who"))
        assertEquals("who", scope("Game").parameterWithoutActor(word("Positionable")))
        assertNull(scope("Game").parameterWithoutActor(word("Positionable", hasDefault = true)))
        assertNull(scope("Game", OtherActor("Dog")).parameterWithoutActor(word("Positionable")))
    }

    @Test
    fun aFunctionTakingAClassNoActorTypeHasIsOfferedNowhere() {
        fun isOffered(kotlinType: String, hasDefault: Boolean = false) = word(kotlinType, hasDefault).fits("Wall", BlockTypeKind.ACTOR, ActorTypeFamily(listOf(animal, dog, wall)))
        assertTrue(isOffered("Dog"))
        assertTrue(isOffered("AnimalBase"))
        assertFalse(isOffered("DogBase"))
        assertFalse(isOffered("Game"))
        assertTrue(isOffered("Game", hasDefault = true))
    }

    @Test
    fun aBlockGivingTheOtherActorReachesIt() {
        fun call(value: ActorValue) = BlockDefinition.If(ConditionDefinition.Result("game.act", arguments = listOf(BlockArgument.Actor("who", value))))
        assertTrue(call(ActorValue.OTHER).reachesOther(emptyList()))
        assertFalse(call(ActorValue.THIS).reachesOther(emptyList()))
    }
}
