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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.EveryBlockTypes
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KotlinBlockNamesTest {
    private fun namesIn(scope: BlockScope) = KotlinBlockNames.of(scope).map { "${it.name}: ${it.type}" }

    @Test
    fun whatTheEventHasComesFirstAndHidesThePropertiesCalledTheSame() {
        val enemy = ActorTypeDefinition(name = "Enemy")
        val hit = EventDefinition(EventType.COLLISION, otherActorType = "Enemy", locals = listOf(PropertyDefinition.Text("speed")))
        val ball = ActorTypeDefinition(name = "Ball", properties = listOf(PropertyDefinition.Number("speed"), PropertyDefinition.Toggle("isFast")), events = listOf(hit))
        assertEquals(
            listOf("other: Enemy", "speed: String", "isFast: Boolean", "body: BoxBody", "velocity: SceneOffset", "actorManager: ActorManager", "viewportManager: ViewportManager"),
            namesIn(BlockScope.of(ball, listOf(ball, enemy)).forEvent(hit)),
        )
    }

    @Test
    fun aManagerTypeHasNoBody() {
        val game = ManagerTypeDefinition(name = "Game", properties = listOf(PropertyDefinition.Number("score")))
        assertEquals(
            listOf("deltaTimeInMilliseconds: Int", "score: Float", "actorManager: ActorManager", "viewportManager: ViewportManager"),
            namesIn(BlockScope.of(game, listOf(game)).forEvent(EventDefinition(EventType.EVERY_FRAME))),
        )
    }

    /**
     * Every parameter of the function an Event's Blocks run in is listed, with the type it has there, but the generated code's own.
     */
    @Test
    fun everyParameterOfTheGeneratedFunctionsIsListed() {
        val checked = HashSet<EventType>()
        EveryBlockTypes.all.forEach { type ->
            val scope = BlockScope.of(type, EveryBlockTypes.all, customEvents = EveryBlockTypes.customEvents)
            type.events.forEach { event ->
                val function = EventFunctions.of(event, scope) ?: return@forEach
                val parameters = function.signature.substringAfter('(').substringBeforeLast(')').split(", ").filter { it.isNotEmpty() && !it.startsWith("_") }
                assertEquals(emptyList(), parameters - namesIn(scope.forEvent(event)).toSet(), "${type.name}, ${function.signature}")
                checked += event.type
            }
        }
        assertTrue(checked.containsAll(listOf(EventType.EDGE_TOUCHED, EventType.COLLISION, EventType.CUSTOM_BLOCK, EventType.CUSTOM_EVENT, EventType.STATE_ROUTINE, EventType.ROUTINE)), "$checked")
    }
}
