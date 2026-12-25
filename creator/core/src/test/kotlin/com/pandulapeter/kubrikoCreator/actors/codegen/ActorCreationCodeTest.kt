/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import kotlin.test.Test
import kotlin.test.assertEquals

class ActorCreationCodeTest {
    private val ball = ActorTypeDefinition(name = "Ball", properties = listOf(PropertyDefinition.Number("speed")))
    private val enemy = ActorTypeDefinition(name = "Enemy", isOnlyParent = true, states = listOf("idle", "holding"), carriedActors = listOf(CarriedActor("holding", "it", "Ball")), properties = listOf(PropertyDefinition.Number("hp")))
    private val bat = ActorTypeDefinition(name = "Bat", parent = "Enemy", states = listOf("asleep"))
    private val types = listOf(ball, enemy, bat)

    private fun namesOf(vararg changedByHand: String) = typesOf(*changedByHand).map { it.name }

    private fun typesOf(vararg changedByHand: String) = ActorCreationCode.typesOf(GeneratedFamilies(types, emptyList(), emptySet(), ActorTypeFamily(types)), changedByHand.toSet())

    @Test
    fun aTypeHasWhatItInherits() = assertEquals(
        listOf(
            ActorCreationCode.CreatedType("Ball", ball.properties, stateClass = null, states = emptyList(), carryingStates = emptySet(), cast = emptyList()),
            ActorCreationCode.CreatedType("Bat", enemy.properties, "EnemyBase", listOf("idle", "holding", "asleep"), setOf("holding"), cast = emptyList()),
        ),
        typesOf(),
    )

    @Test
    fun whatWasChangedByHandIsLeftOutWithWhatInheritsFromIt() {
        assertEquals(listOf("Bat"), namesOf("Ball"))
        assertEquals(listOf("Ball"), namesOf("Enemy"))
        assertEquals(listOf("Ball"), namesOf("Bat"))
    }
}
