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

import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.AnimatedValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class SolidCodeTest {
    private val wall = ActorTypeDefinition(name = "Wall", shape = ActorShape.RECTANGLE, isSolid = true)

    private fun everyFrame(vararg blocks: BlockDefinition) = EventDefinition(EventType.EVERY_FRAME, blocks = blocks.toList())

    private fun generate(definition: ActorTypeDefinition, vararg others: ActorTypeDefinition): String {
        val types = listOf(definition) + others
        val families = GeneratedFamilies(types, emptyList(), emptySet(), ActorTypeFamily(types), navigatingActorTypeNames = PluginManagers.of(types).navigatingActorTypeNames)
        return ActorTypeCodeGenerator.generateActorType(definition, "com.example.game", types.map { it.name }, actorTypes = types, families = families)
    }

    private fun canMove(definition: ActorTypeDefinition, vararg others: ActorTypeDefinition, managers: List<ManagerTypeDefinition> = emptyList(), kotlinParents: List<KotlinParent> = emptyList()): Boolean {
        val types = listOf(definition) + others
        return SolidCode.canMove(definition.name, GeneratedFamilies(types, managers, emptySet(), ActorTypeFamily(types), kotlinParents = kotlinParents))
    }

    @Test
    fun whatNothingMovesHasAMaskButNoUpdate() {
        val code = generate(wall)
        assertContains(code, "GeneratedNamedActor, GeneratedSolids.Solid {\n")
        assertContains(code, "    override val collisionMask")
        assertContains(code, "        _solid.enter(kubriko)\n")
        assertFalse("fun update" in code || "_canMove" in code, code)
    }

    @Test
    fun whatMovesStepsFromWhereItIsAndRunsItsCollisionsLast() {
        val code = generate(wall.copy(events = listOf(everyFrame(BlockDefinition.SetVelocity()))))
        assertContains(code, "    override val _canMove get() = true\n")
        assertContains(code, "        collisionMask.position = bodyCenter\n        collisionMask.rotation = body.rotation\n        body.position += _solid.step(this, velocity, deltaTimeInMilliseconds.coerceAtMost(100) / 1000f)\n")
        assertContains(code, "        collisionMask.rotation = body.rotation\n        _solid.finish(this)\n    }\n")
    }

    @Test
    fun aFamilysMembersSayWhatDiffersFromItsBaseClass() {
        val enemy = ActorTypeDefinition(name = "Enemy", isSolid = true)
        val ghost = ActorTypeDefinition(name = "Ghost", parent = "Enemy", isSolid = false, events = listOf(everyFrame(BlockDefinition.JumpTo())))
        val runner = ActorTypeDefinition(name = "Runner", parent = "Enemy", events = listOf(everyFrame(BlockDefinition.SetVelocity())))
        val enemyCode = generate(enemy, ghost, runner)
        assertContains(enemyCode, "    final override val _solid = GeneratedSolids.Body()\n    override val _isInTheWay get() = !isRemoved\n")
        assertFalse("_canMove" in enemyCode, enemyCode)
        val ghostCode = generate(ghost, enemy, runner)
        assertContains(ghostCode, "    override val _isInTheWay get() = false\n")
        assertFalse("_canMove" in ghostCode, ghostCode)
        val runnerCode = generate(runner, enemy, ghost)
        assertContains(runnerCode, "    override val _canMove get() = true\n")
        assertFalse("_isInTheWay" in runnerCode, runnerCode)
    }

    @Test
    fun whatIsNotSolidHasNothingOfIt() = assertFalse("olid" in generate(wall.copy(isSolid = false)))

    @Test
    fun oneThatWalksSomewhereIsAnObstacleOfOthersAndGoesAroundThem() {
        val walker = wall.copy(events = listOf(EventDefinition(EventType.ROUTINE, routine = "walk", blocks = listOf(MovingBlock.WalkTo()))))
        val code = generate(walker)
        assertContains(code, "GeneratedNamedActor, GeneratedNavigation.Obstacle {\n")
        assertContains(code, "        _navigation.enter(kubriko)\n")
        assertContains(code, "        val next = _navigation.next(this, x, y, speed, deltaTimeInMilliseconds)\n")
        assertFalse("stayInside" in code, code)
        assertContains(generate(walker.copy(staysInsideScene = true)), "        _navigation.stayInside(leftEdge, topEdge, rightEdge, bottomEdge)\n")
        // What it goes around needs nothing but to be one.
        val gate = generate(ActorTypeDefinition(name = "Gate", isSolid = true), walker)
        assertContains(gate, "GeneratedNavigation.Obstacle {\n")
        assertFalse("_navigation" in gate, gate)
    }

    @Test
    fun whatIsNotSolidOrHasNoPlaceToGetToMovesStraight() {
        val fleeing = wall.copy(events = listOf(EventDefinition(EventType.ROUTINE, routine = "flee", blocks = listOf(MovingBlock.KeepAway()))))
        val ghost = ActorTypeDefinition(name = "Ghost", events = listOf(EventDefinition(EventType.ROUTINE, routine = "walk", blocks = listOf(MovingBlock.WalkTo()))))
        listOf(generate(fleeing), generate(ghost, wall)).forEach { assertFalse("avigation" in it, it) }
    }

    @Test
    fun onlyTheMembersOfAFamilyThatStayInsideTheSceneKeepTheirWaysInside() {
        val walker = ActorTypeDefinition(name = "Walker", isSolid = true, events = listOf(EventDefinition(EventType.ROUTINE, routine = "walk", blocks = listOf(MovingBlock.WalkTo()))))
        val code = generate(walker, ActorTypeDefinition(name = "Keeper", parent = "Walker", staysInsideScene = true))
        assertContains(code, "        if (staysInsideScene) _navigation.stayInside(leftEdge, topEdge, rightEdge, bottomEdge)\n")
    }

    @Test
    fun aHandWrittenParentCanMoveItsActorsAsItUpdatesOrHearsInput() {
        val gate = wall.copy(parent = "game.Walker")
        fun canMove(parent: KotlinParent) = canMove(gate, kotlinParents = listOf(parent))
        val walker = KotlinParent("game.Walker", "Walker.kt")
        assertFalse(canMove(walker))
        assertEquals(true, canMove(walker.copy(overrides = setOf("update"))))
        assertEquals(true, canMove(walker.copy(overrides = setOf("handleActiveKeys"), inputTraits = setOf("KeyboardInputAware"))))
    }

    @Test
    fun anActorCanMoveByItsOwnBlocksThoseItInheritsAndThoseOfOthers() {
        assertFalse(canMove(wall))
        listOf(BlockDefinition.JumpTo(), BlockDefinition.MoveWithKeys(), MovingBlock.WalkTo(), BlockDefinition.Kotlin("x()"), BlockDefinition.Animate(AnimatedValue.Position())).forEach {
            assertEquals(true, canMove(wall.copy(events = listOf(everyFrame(it)))), "$it")
        }
        listOf(BlockDefinition.Stop(), BlockDefinition.SetVelocity(onOther = true), BlockDefinition.Animate(), MovingBlock.TurnTowards(), MovingBlock.SlowToStop()).forEach {
            assertFalse(canMove(wall.copy(events = listOf(everyFrame(it)))), "$it")
        }
        assertEquals(true, canMove(ActorTypeDefinition(name = "Gate", parent = "Wall"), wall.copy(events = listOf(everyFrame(BlockDefinition.JumpTo())))))
        listOf(BlockDefinition.SetVelocity(onOther = true), BlockDefinition.JumpTo(onOther = true)).forEach {
            val mover = ManagerTypeDefinition(name = "Mover", events = listOf(everyFrame(BlockDefinition.WithActors("Wall"), it, BlockDefinition.End)))
            assertEquals(true, canMove(wall, managers = listOf(mover)), "$it")
        }
    }
}
