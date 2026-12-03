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
        assertEquals(mapOf<String, ActorValue?>("who" to null), scope("Game").actorsGivenTo(word("Positionable"), emptyList()))
        assertEquals(emptyMap(), scope("Game").actorsGivenTo(word("Positionable", hasDefault = true), emptyList()))
        assertEquals(mapOf<String, ActorValue?>("who" to ActorValue.OTHER), scope("Game", OtherActor("Dog")).actorsGivenTo(word("Positionable"), emptyList()))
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
    fun twoActorsAreDifferentOnesUnlessToldOtherwise() {
        val parameters = listOf("first", "second").map { KotlinWord.Parameter(PropertyDefinition.Actor(it), "Positionable") }
        val word = word("Positionable").copy(parameters = parameters)
        fun given(scope: BlockScope, vararg arguments: BlockArgument) = scope.actorsGivenTo(word, arguments.toList()).values.toList()
        val withOther = scope("Wall", OtherActor("Dog"))
        assertEquals(listOf<ActorValue?>(ActorValue.OTHER, ActorValue.THIS), given(withOther))
        assertEquals(listOf<ActorValue?>(ActorValue.THIS, ActorValue.OTHER), given(withOther, BlockArgument.Actor("first", ActorValue.THIS)))
        assertEquals(listOf<ActorValue?>(ActorValue.THIS, ActorValue.THIS), given(scope("Wall")))
        assertEquals(listOf(null, ActorValue.THIS), given(scope("Wall"), BlockArgument.Actor("first", ActorValue.OTHER)))
    }

    @Test
    fun aParameterOfAnUnknownClassIsLeftToItsDefault() =
        assertEquals(emptyList(), KotlinWord.signaturesCalledBy("Wall", BlockTypeKind.ACTOR, ActorTypeFamily(listOf(wall)), listOf(word("Double", hasDefault = true))).single().parameters)
}
