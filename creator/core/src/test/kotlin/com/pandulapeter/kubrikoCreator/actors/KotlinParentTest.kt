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

class KotlinParentTest {
    private val walker = KotlinParent("game.Walker", "Walker.kt", properties = listOf(PropertyDefinition.Number("pace")), memberNames = setOf("stride"))

    @Test
    fun aTypeGetsThePropertiesItsHandWrittenParentNeeds() {
        val dog = ActorTypeDefinition("Dog", parent = "game.Walker", properties = listOf(PropertyDefinition.Text("title")))
        val puppy = ActorTypeDefinition("Puppy", parent = "Dog")
        assertEquals(listOf(dog.copy(properties = walker.properties + dog.properties), puppy), KotlinParent.applyTo(listOf(dog, puppy), listOf(walker)))
    }

    @Test
    fun aHandWrittenParentThatIsGoneOrClashesIsLeftOut() {
        val dog = ActorTypeDefinition("Dog", parent = "game.Walker")
        val puppy = ActorTypeDefinition("Puppy", parent = "Dog", properties = listOf(PropertyDefinition.Number("stride")))
        assertEquals(listOf(dog.copy(parent = null), puppy), KotlinParent.applyTo(listOf(dog, puppy), listOf(walker)))
        assertEquals(listOf(dog.copy(parent = null)), KotlinParent.applyTo(listOf(dog), emptyList()))
    }

    @Test
    fun aHandWrittenParentStaysWithTheChildrenOfADeletedType() {
        val dog = ActorTypeDefinition("Dog", parent = "game.Walker", properties = walker.properties)
        val family = ActorTypeFamily(listOf(dog, ActorTypeDefinition("Puppy", parent = "Dog")))
        assertEquals("game.Walker", family.withoutParent("Puppy", customEvents = emptyList())?.parent)
    }
}
