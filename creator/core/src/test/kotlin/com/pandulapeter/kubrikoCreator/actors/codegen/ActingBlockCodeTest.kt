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

import com.pandulapeter.kubrikoCreator.actors.ActingBlock
import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition.WithActors
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * The code of the Blocks acting on the other Actor, and of the classes they act on.
 */
class ActingBlockCodeTest {
    private val ball = ActorTypeDefinition("Ball", properties = listOf(PropertyDefinition.Number("power")))
    private val game = ManagerTypeDefinition("Game")
    private val wall = ActorTypeDefinition("Wall", shape = ActorShape.RECTANGLE)
    private val types = listOf(ball, wall, game)

    private fun line(block: ActingBlock, other: OtherActor? = OtherActor("Wall"), type: BlockTypeDefinition = ball) =
        BlockCodeGenerator.blockCode(block, EventType.EVERY_FRAME, BlockScope.of(type, types).copy(otherActor = other)).lines.single()

    private fun generate(definition: ActorTypeDefinition, vararg others: BlockTypeDefinition, customEvents: List<CustomEventDefinition> = emptyList()): String {
        val all = listOf(definition) + others
        val actorTypes = all.filterIsInstance<ActorTypeDefinition>()
        val family = ActorTypeFamily(actorTypes)
        val collidableActorTypeNames = PluginManagers.of(all, family = family).collidableActorTypeNames
        val families = GeneratedFamilies(
            actorTypes = actorTypes,
            managerTypes = all.filterIsInstance<ManagerTypeDefinition>(),
            collidableActorTypeNames = collidableActorTypeNames,
            family = family,
            customEvents = customEvents,
        )
        return ActorTypeCodeGenerator.generateActorType(
            definition = definition,
            packageName = "com.example.game",
            knownActorTypeNames = actorTypes.map { it.name },
            collidableActorTypeNames = collidableActorTypeNames,
            actorTypes = actorTypes,
            families = families,
        )
    }

    private fun gameDoing(vararg blocks: BlockDefinition, to: String = "Wall") =
        game.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(WithActors(to)) + blocks + BlockDefinition.End)))

    @Test
    fun theValuesAreStillTheActorsWhoseBlockItIs() {
        assertEquals("velocity = SceneOffset(power.sceneUnit, 0f.sceneUnit)", line(BlockDefinition.SetVelocity(NumberValue.Property("power"), NumberValue.Fixed(0f))))
        assertEquals(
            "GeneratedOtherActor.of(other)?.let { _other -> _other.velocity = SceneOffset(power.sceneUnit, 0f.sceneUnit) }",
            line(BlockDefinition.SetVelocity(NumberValue.Property("power"), NumberValue.Fixed(0f), onOther = true)),
        )
    }

    @Test
    fun anOtherActorOfAnyTypeJumpsOnlyIfItHasAPosition() {
        val jump = BlockDefinition.JumpTo(NumberValue.Fixed(1f), NumberValue.Fixed(2f), onOther = true)
        assertEquals("other.body.position = SceneOffset(1f.sceneUnit, 2f.sceneUnit)", line(jump))
        assertEquals("if (other is com.pandulapeter.kubriko.actor.traits.Positionable) other.body.position = SceneOffset(1f.sceneUnit, 2f.sceneUnit)", line(jump, OtherActor()))
    }

    @Test
    fun anActorReceivingItsOwnEventKeepsMoving() {
        val towards = BlockCodeGenerator.blockCode(BlockDefinition.MoveTowardsOther(), EventType.CUSTOM_EVENT, BlockScope.of(ball, types).copy(otherActor = OtherActor())).lines.single()
        assertContains(towards, "if (other is com.pandulapeter.kubriko.actor.traits.Positionable && other !== this) velocity = ")
    }

    @Test
    fun aManagerTypeOnlyActsOnTheOtherActor() {
        assertEquals("GeneratedOtherActor.of(other)?.let { _other -> _other._setScale(2f) }", line(BlockDefinition.SetScale(NumberValue.Fixed(2f), onOther = true), type = game))
        assertEquals("// This Block only works in an Actor type.", line(BlockDefinition.SetScale(), type = game))
        assertEquals("// This Block acts on the other Actor, and there is none here.", line(BlockDefinition.SetScale(onOther = true), other = null, type = game))
    }

    @Test
    fun onlyAnActorThatIsMovedStartsUpdating() {
        val untouched = generate(wall, gameDoing(BlockDefinition.Stop(onOther = true), to = "Ball"), ball)
        assertFalse("GeneratedOtherActor" in untouched, untouched)
        val painted = generate(wall, gameDoing(BlockDefinition.SetOpacity(onOther = true)))
        assertContains(painted, "GeneratedOtherActor")
        assertContains(painted, "    override var opacity = 1f\n")
        assertFalse("Dynamic" in painted, painted)
        val jumping = generate(wall, gameDoing(BlockDefinition.JumpTo(onOther = true)))
        assertFalse("GeneratedOtherActor" in jumping || "Dynamic" in jumping, jumping)
        assertContains(generate(wall, gameDoing(BlockDefinition.MoveInDirection(onOther = true))), "    override var velocity = SceneOffset.Zero\n")
    }

    @Test
    fun theMaskOfACollidableActorFollowsWhatOthersDoToIt() {
        val hitting = ball.copy(events = listOf(EventDefinition(EventType.COLLISION, otherActorType = "Wall")))
        val still = generate(wall, hitting)
        assertFalse("Dynamic" in still, still)
        assertContains(generate(wall, hitting, gameDoing(BlockDefinition.JumpTo(onOther = true))), "collisionMask.position = ")
        assertContains(generate(wall, hitting, gameDoing(BlockDefinition.SetSize(onOther = true))), "collisionMask.size = body.size")
    }

    @Test
    fun aFamilysBaseClassIsActedOnForAnyOfItsTypes() {
        val gate = ActorTypeDefinition("Gate", parent = "Wall")
        assertContains(generate(wall, gate, gameDoing(BlockDefinition.ChangeScale(onOther = true), to = "Gate")), "    final override fun _changeScale(by: Float) {\n")
    }

    @Test
    fun whoSentACustomEventIsActedOnAsTheTypesSendingIt() {
        val customEvents = listOf(CustomEventDefinition("Hit", hasSender = true))
        val sender = wall.copy(events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.SendEvent("Hit")))))
        val receiver = game.copy(events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit", blocks = listOf(BlockDefinition.SetOpacity(onOther = true)))))
        assertContains(generate(sender, receiver, customEvents = customEvents), "GeneratedOtherActor")
        assertFalse("GeneratedOtherActor" in generate(ball, sender, receiver, customEvents = customEvents))
        val kotlinSender = ball.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("generatedScenes.sendHit(this)")))))
        assertContains(generate(kotlinSender, sender, receiver, customEvents = customEvents), "GeneratedOtherActor")
        assertContains(generate(wall, receiver, customEvents = customEvents), "GeneratedOtherActor", message = "Only hand-written Kotlin can send it.")
    }
}
