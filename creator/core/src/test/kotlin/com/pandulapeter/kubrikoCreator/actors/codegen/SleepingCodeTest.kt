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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class SleepingCodeTest {
    private val stop = listOf(BlockDefinition.Stop())
    private val frame = EventDefinition(EventType.EVERY_FRAME, blocks = stop)
    private val hit = EventDefinition(EventType.COLLISION, otherActorType = "Wall", blocks = stop)
    private val press = EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = stop)
    private val bat = ActorTypeDefinition(name = "Bat", sleepsFarAway = true, events = listOf(frame))
    private val wall = ActorTypeDefinition(name = "Wall")

    private fun generate(definition: ActorTypeDefinition, vararg others: ActorTypeDefinition): String {
        val types = listOf(definition, wall) + others
        return ActorTypeCodeGenerator.generateActorType(definition, "com.example.game", types.map { it.name }, actorTypes = types, families = GeneratedFamilies(types, emptyList(), emptySet(), ActorTypeFamily(types)))
    }

    @Test
    fun oneThatSleepsIsLeftToKubriko() {
        assertContains(generate(bat.copy(sleepsFarAway = null)), "    override val isAlwaysActive = true\n")
        val code = generate(bat)
        assertContains(code, "    override val isAlwaysActive get() = !_isStarted\n")
        assertFalse("_isAwake" in code, code)
    }

    @Test
    fun whatReachesItFromOutsideAsksWhetherItIsAwake() {
        val code = generate(bat.copy(events = listOf(hit, press)))
        assertContains(code, "    override fun onCollisionDetected(collidables: List<Collidable>) {\n        if (_isIdle) return\n        if (!_isAwake()) return\n")
        assertContains(code, "    override fun onKeyPressed(key: Key) {\n        if (_isIdle) return\n        if (!_isAwake()) return\n")
        assertContains(code, "    override fun update(")
        assertContains(generate(bat.copy(isSolid = true, events = listOf(hit))), "_collideWith(other: Collidable) {\n        if (_isIdle) return\n        if (!_isAwake()) return\n")
        assertFalse("_isAwake" in generate(bat.copy(sleepsFarAway = false, events = listOf(hit, press))))
    }

    @Test
    fun onlyTheMembersOfAFamilyThatSleepDo() {
        val awake = ActorTypeDefinition(name = "Flying", events = listOf(frame))
        val asleep = ActorTypeDefinition(name = "Moth", parent = "Flying", sleepsFarAway = true)
        val heir = ActorTypeDefinition(name = "Lunar", parent = "Moth")
        val codes = listOf(awake, asleep, heir).map { type -> generate(type, *(listOf(awake, asleep, heir) - type).toTypedArray()) }
        assertContains(codes[0], "    override val isAlwaysActive = true\n")
        assertEquals(listOf(false, true, true), codes.map { "    override val isAlwaysActive get() = !_isStarted\n" in it })
    }

    @Test
    fun oneWhoseFamilyStartsAsItIsAddedSleepsFromThen() {
        assertEquals("    override val isAlwaysActive = false", SleepingCode.sleepsLine(startsOnFrame = false))
    }
}
