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

import com.pandulapeter.kubrikoCreator.actors.store.DefinitionJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CarriedActorScopeTest {
    private val cat = ActorTypeDefinition("Cat")
    private val animal = ActorTypeDefinition("Animal", states = listOf("idle", "fleeing"), carriedActors = listOf(CarriedActor("fleeing", "scarer", "Cat")))
    private val dog = ActorTypeDefinition("Dog", parent = "Animal")
    private val scope = BlockScope.of(dog, listOf(cat, animal, dog))

    @Test
    fun theEventsAboutOrLimitedToACarryingStateHaveItsActorAsTheirOtherActorThroughoutTheFamily() {
        val carried = OtherActor("Cat", "scarer")
        assertEquals(carried, scope.forEvent(EventDefinition(EventType.EVERY_FRAME, state = "fleeing")).otherActor)
        assertEquals(carried, scope.forEvent(EventDefinition(EventType.STATE_STARTED, state = "fleeing")).otherActor)
        assertEquals(carried, scope.forEvent(EventDefinition(EventType.STATE_ENDED, state = "fleeing")).otherActor)
        assertNull(scope.forEvent(EventDefinition(EventType.EVERY_FRAME, state = "idle")).otherActor)
        assertNull(scope.forEvent(EventDefinition(EventType.EVERY_FRAME)).otherActor)
    }

    @Test
    fun aCollisionKeepsTheActorItHit() {
        assertEquals(OtherActor("Animal"), scope.forEvent(EventDefinition(EventType.COLLISION, otherActorType = "Animal", state = "fleeing")).otherActor)
    }

    @Test
    fun aStatesCarriedActorIsReadFromTheTopmostTypeDeclaringIt() {
        assertEquals(mapOf("fleeing" to CarriedActor("fleeing", "scarer", "Cat")), ActorTypeFamily(listOf(cat, animal, dog)).carriedActorsOf("Dog"))
        val stray = dog.copy(carriedActors = listOf(CarriedActor("fleeing", "chaser", "Dog"), CarriedActor("gone", "x", "Cat")))
        assertEquals(mapOf("fleeing" to CarriedActor("fleeing", "scarer", "Cat")), ActorTypeFamily(listOf(cat, animal, stray)).carriedActorsOf("Dog"))
    }

    @Test
    fun aCarriedActorWithoutANameInItsFileIsCalledTargetAndKeepsTheNameWhenWritten() {
        val dog = DefinitionJson.decode(ActorTypeDefinition.serializer(), """{"name":"Dog","states":["idle","chasing"],"carriedActors":[{"state":"chasing","actorType":"Cat"}]}""")
        assertEquals(listOf(CarriedActor("chasing", "target", "Cat")), dog.carriedActors)
        assertTrue("\"name\":\"target\"" in DefinitionJson.encode(ActorTypeDefinition.serializer(), dog).replace(" ", ""))
    }
}
