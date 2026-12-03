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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import kotlin.test.Test
import kotlin.test.assertEquals

class AddActorCodeTest {
    private val bullet = ActorTypeDefinition("Bullet", properties = listOf(PropertyDefinition.Number("power")))
    private val rocket = ActorTypeDefinition("Rocket", parent = "Bullet", properties = listOf(PropertyDefinition.Number("fuel")))
    private val gun = ActorTypeDefinition("Gun", properties = listOf(PropertyDefinition.Number("power"), PropertyDefinition.ActorType("ammo", "Bullet")))
    private val scope = BlockScope.of(gun, listOf(bullet, rocket, gun))

    private fun lines(actorType: ActorTypeValue, vararg arguments: BlockArgument) =
        BlockCodeGenerator.eventCode(listOf(BlockDefinition.AddActor(actorType, arguments = arguments.toList())), EventType.EVERY_FRAME, scope).lines

    @Test
    fun theNewActorGetsItsValuesBeforeItIsAddedReadFromTheOneAddingIt() {
        val code = lines(ActorTypeValue.Fixed("Rocket"), BlockArgument.Number("power", NumberValue.Property("power")), BlockArgument.Number("fuel", NumberValue.Fixed(5f)))
        assertEquals(listOf("    _added.power = power", "    _added.fuel = 5f", "})"), code.drop(1))
        assertEquals(true, code.first().startsWith("actorManager.add(Rocket.metadata.instantiate(") && code.first().endsWith(").restore().also { _added ->"), code.first())
    }

    @Test
    fun aValueTheNewActorHasNoPropertyForIsLeftOut() {
        val plain = lines(ActorTypeValue.Fixed("Bullet"))
        assertEquals(plain, lines(ActorTypeValue.Fixed("Bullet"), BlockArgument.Number("fuel"), BlockArgument.Text("power")))
        assertEquals(2 + 1, lines(ActorTypeValue.Fixed("Bullet"), BlockArgument.Number("power"), BlockArgument.Number("power")).size, "Given twice, it is set once.")
        assertEquals(lines(ActorTypeValue.Property("ammo")), lines(ActorTypeValue.Property("ammo"), BlockArgument.Number("power")), "Its type isn't known before the game runs.")
    }
}
