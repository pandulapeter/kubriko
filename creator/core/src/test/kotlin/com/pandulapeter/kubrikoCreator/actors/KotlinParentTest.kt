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
    fun theSpritesOfAFamilyItsHandWrittenParentDrawsAreNotDrawn() {
        val dog = ActorTypeDefinition("Dog", parent = "game.Walker", sprite = "drawable/dog.png", tintsSprite = true)
        val puppy = ActorTypeDefinition("Puppy", parent = "Dog", sprite = "drawable/puppy.png")
        val cat = ActorTypeDefinition("Cat", sprite = "drawable/cat.png")
        val types = listOf(dog, puppy, cat)
        assertEquals(types, KotlinParent.withSpritesDrawn(types, listOf(walker)))
        assertEquals(listOf(dog.copy(sprite = null, tintsSprite = null), puppy.copy(sprite = null), cat), KotlinParent.withSpritesDrawn(types, listOf(walker.copy(isDrawn = true))))
    }

    @Test
    fun whetherAFamilyIsDrawnByItsHandWrittenParentIsWorkedOutOncePerFamily() {
        var readings = 0
        val counted = object : AbstractList<PropertyDefinition>() {
            override val size get() = 0.also { readings++ }

            override fun get(index: Int) = throw IndexOutOfBoundsException()
        }
        val dog = ActorTypeDefinition("Dog", parent = "game.Walker")
        fun readingsWith(puppies: Int): Int {
            readings = 0
            KotlinParent.withSpritesDrawn(listOf(dog.copy(properties = counted)) + List(puppies) { ActorTypeDefinition("Puppy$it", parent = "Dog") }, listOf(walker.copy(isDrawn = true)))
            return readings
        }
        assertEquals(readingsWith(puppies = 1), readingsWith(puppies = 20))
    }

    @Test
    fun aFamilyItsHandWrittenParentLeavesNoRoomForKeepsItsSprites() {
        val dog = ActorTypeDefinition("Dog", parent = "game.Walker", sprite = "drawable/dog.png", properties = listOf(PropertyDefinition.Number("speed")))
        val drawing = walker.copy(isDrawn = true, memberNames = setOf("speed"))
        assertEquals(listOf(dog.copy(parent = null)), KotlinParent.applyTo(listOf(dog), listOf(drawing)))
    }

    @Test
    fun aHandWrittenParentStaysWithTheChildrenOfADeletedType() {
        val dog = ActorTypeDefinition("Dog", parent = "game.Walker", properties = walker.properties)
        val family = ActorTypeFamily(listOf(dog, ActorTypeDefinition("Puppy", parent = "Dog")))
        assertEquals("game.Walker", family.withoutParent("Puppy", customEvents = emptyList())?.parent)
    }

    @Test
    fun aMemberIsCalledByTheWholeFamilyOfItsClass() {
        val family = ActorTypeFamily(listOf(ActorTypeDefinition("Dog", parent = "game.Walker"), ActorTypeDefinition("Puppy", parent = "Dog"), ActorTypeDefinition("Cat")))
        val word = KotlinWord("game.Creature.rest", receiver = null, path = "Walker.kt", parameters = emptyList(), sentence = "Rest", owner = "game.Creature", parents = setOf("game.Walker"))
        assertEquals(listOf("Dog", "Puppy"), listOf("Dog", "Puppy", "Cat").filter { word.fits(checkNotNull(family.definitionOf(it)), family) })
    }

    @Test
    fun aManagerTypeOnlyExtendsAManager() {
        val record = KotlinParent("game.Record", "Record.kt", kind = BlockTypeKind.MANAGER, properties = listOf(PropertyDefinition.Number("pages")))
        val score = ManagerTypeDefinition("Score", parent = "game.Record")
        val dog = ActorTypeDefinition("Dog", parent = "game.Record")
        val lives = ManagerTypeDefinition("Lives", parent = "game.Walker")
        assertEquals(
            listOf(score.copy(properties = record.properties), dog.copy(parent = null), lives.copy(parent = null)),
            KotlinParent.applyTo(listOf(score, dog, lives), listOf(record, walker)),
        )
    }
}
