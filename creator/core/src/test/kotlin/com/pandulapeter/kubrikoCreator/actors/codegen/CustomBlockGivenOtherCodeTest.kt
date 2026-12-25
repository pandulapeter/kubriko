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
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The functions of custom Blocks given another Actor, and their calls.
 */
class CustomBlockGivenOtherCodeTest {
    private val hit = EventDefinition(EventType.CUSTOM_BLOCK, name = "hit", otherActorType = "Enemy", parameters = listOf(PropertyDefinition.Number("damage", 1f)))
    private val remove = EventDefinition(EventType.CUSTOM_BLOCK, name = "vanish", otherActorType = "Enemy", blocks = listOf(BlockDefinition.RemoveOther))
    private val strength = EventDefinition(EventType.CUSTOM_BLOCK, name = "strengthOf", otherActorType = "Boss", result = CustomBlockResult.NUMBER)
    private val enemy = ActorTypeDefinition("Enemy")
    private val boss = ActorTypeDefinition("Boss", parent = "Enemy")
    private val ball = ActorTypeDefinition("Ball", properties = listOf(PropertyDefinition.Number("power")), events = listOf(hit, remove, strength))
    private val game = ManagerTypeDefinition("Game", events = listOf(remove))
    private val types: List<BlockTypeDefinition> = listOf(enemy, boss, ball, game)

    private fun scope(other: String?) = BlockScope.of(ball, types).copy(otherActor = other?.let(::OtherActor))

    private fun lineOf(other: String?, block: BlockDefinition) = BlockCodeGenerator.eventCode(listOf(block), EventType.EVERY_FRAME, scope(other)).lines.single()

    private val call = BlockDefinition.CallBlock("hit", arguments = listOf(BlockArgument.Number("damage", NumberValue.Fixed(2f))))

    @Test
    fun itsFunctionTakesTheOtherActorFirst() {
        val function = { event: EventDefinition -> EventFunctions.of(event, scope(null))?.let { it.signature to it.call } }
        assertEquals("hit(other: EnemyBase, damage: Float)" to "hit(other, damage)", function(hit))
        assertEquals("vanish(other: EnemyBase)" to "vanish(other)", function(remove))
        assertEquals("strengthOf(other: Boss): Float" to "strengthOf(other)", function(strength))
        assertEquals(null, function(hit.copy(otherActorType = "Gone")))
    }

    @Test
    fun aCallHandsOnTheOtherActorWhereItIsOne() {
        assertEquals("hit(other, 2f)", lineOf("Enemy", call))
        assertEquals("hit(other, 2f)", lineOf("Boss", call))
        assertEquals("gameManager.vanish(other)", lineOf("Boss", BlockDefinition.CallBlock("vanish", manager = "Game")))
        val read = BlockDefinition.SetNumber("power", NumberValue.Result("strengthOf"))
        assertEquals("power = strengthOf(other)", lineOf("Boss", read))
        assertEquals("power = 0f", lineOf("Enemy", read), "It may not be a Boss.")
    }

    @Test
    fun aCallWithoutSuchAnOtherActorIsAComment() {
        listOf(null, "Ball").forEach { other -> assertEquals("// There is no other Actor here that is a Enemy, which hit needs.", lineOf(other, call)) }
    }

    @Test
    fun itNeverTakesTime() {
        val waiting = ball.copy(events = listOf(hit.copy(blocks = listOf(TimeBlock.Wait()))))
        val scope = BlockScope.of(waiting, listOf(enemy, waiting)).forEvent(waiting.events.single())
        val line = BlockCodeGenerator.eventCode(listOf(TimeBlock.Wait()), EventType.CUSTOM_BLOCK, scope).lines.single()
        assertEquals("// The other Actor may be gone by the next frame, so this Block, which takes time, doesn't work in a custom Block given one.", line)
    }
}
