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
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame

class CustomBlockTakingTimeCodeTest {
    private val log = BlockDefinition.Log("Hi")

    private fun generate(definition: ActorTypeDefinition, others: List<ActorTypeDefinition> = emptyList()) =
        ActorTypeCodeGenerator.generateActorType(definition, "com.example.game", actorTypes = listOf(definition) + others, knownActorTypeNames = (listOf(definition) + others).map { it.name })

    private val walk = EventDefinition(
        EventType.CUSTOM_BLOCK,
        name = "walk",
        parameters = listOf(PropertyDefinition.Number("speed", 1f)),
        blocks = listOf(BlockDefinition.ChangeNumber("speed", NumberValue.Fixed(1f)), TimeBlock.Wait(NumberValue.Fixed(2f)), log),
    )

    private val patrol = EventDefinition(EventType.ROUTINE, routine = "patrol", blocks = listOf(BlockDefinition.CallBlock("walk", arguments = listOf(BlockArgument.Number("speed", NumberValue.Fixed(3f)))), log))

    private fun guard(vararg events: EventDefinition) = generate(ActorTypeDefinition("Guard", events = events.toList()))

    @Test
    fun aCallStartsTheCustomBlockAndTheRoutineRunsItsStepsOnceAFrameUntilItEnds() {
        val code = guard(walk, patrol)
        assertContains(code, "    private fun walk(speed: Float) {\n        _walkBlock_speed = speed\n        _walkBlockStep = 0\n        _walkBlockRun++\n        _walkBlockFrame = -1\n    }\n")
        assertContains(
            code,
            "                    walk(3f)\n                    _runPatrolRoutineAwaited = _walkBlockEnds\n                    if (_run != _runPatrolRoutineRun || isRemoved) return\n                    _runPatrolRoutineStep = 1\n                    continue\n" +
                "                }\n                1 -> {\n                    if (_walkBlockFrame != _frame) {\n                        _walkBlockFrame = _frame\n" +
                "                        _walkBlock(deltaTimeInMilliseconds)\n                        if (_walkBlockStep == -1) _walkBlockEnds++\n                    }\n                    if (_walkBlockEnds == _runPatrolRoutineAwaited) return\n" +
                "                    if (_run != _runPatrolRoutineRun || isRemoved) return\n                    _runPatrolRoutineStep = 2\n",
        )
        assertContains(code, "        _frame++\n        val _runPatrolRoutineRunBefore")
    }

    @Test
    fun itsStepsReadItsParametersFromFieldsAndKeepWhatTheyChange() {
        val code = guard(walk, patrol)
        assertContains(code, "    @Suppress(\"UNUSED_VARIABLE\")\n    private fun _walkBlock(deltaTimeInMilliseconds: Int) {\n        var speed = _walkBlock_speed\n        try {\n            val _run = _walkBlockRun\n")
        assertContains(code, "        } finally {\n            _walkBlock_speed = speed\n        }\n")
        assertContains(code, "_walkBlockWait = (2000 - _waitOvershoot).coerceAtLeast(0)\n")
        val reading = guard(walk.copy(blocks = listOf(TimeBlock.Wait())), patrol)
        assertContains(reading, "        val speed = _walkBlock_speed\n        val _run = _walkBlockRun\n")
        assertFalse("finally" in reading)
    }

    @Test
    fun aManagerTypesCustomBlockMovingNoActorTakesNoTime() {
        val hud = ManagerTypeDefinition("Hud", events = listOf(walk.copy(blocks = listOf(MovingBlock.WalkTo(), log)), patrol))
        val code = ManagerTypeCodeGenerator.generateManagerType(hud, "com.example.game")
        assertContains(code, "    fun walk(speed: Float) {\n")
        assertFalse("_walkBlock" in code)
        assertFalse("_frame" in code)
    }

    @Test
    fun aCustomBlockThatTakesNoTimeIsAnOrdinaryFunction() {
        val code = guard(walk.copy(blocks = listOf(log)), patrol)
        assertContains(code, "    private fun walk(speed: Float) {\n")
        assertFalse("_walkBlock" in code)
        assertFalse("_frame" in code)
    }

    @Test
    fun takingTimeGoesThroughTheCustomBlocksCallingOne() {
        val stroll = EventDefinition(EventType.CUSTOM_BLOCK, name = "stroll", blocks = listOf(BlockDefinition.CallBlock("walk"), log))
        val code = guard(walk, stroll, EventDefinition(EventType.ROUTINE, routine = "patrol", blocks = listOf(BlockDefinition.CallBlock("stroll"))))
        assertContains(code, "    private fun _strollBlock(deltaTimeInMilliseconds: Int) {\n")
        assertContains(code, "                    walk(1f)\n                    _strollBlockAwaited = _walkBlockEnds\n                    if (_run != _strollBlockRun || isRemoved) return\n")
        assertContains(code, "                        _walkBlock(deltaTimeInMilliseconds)\n")
    }

    @Test
    fun whereNothingCanWaitACallOfOneThatTakesTimeAndABlockThatDoesAreComments() {
        val withResult = EventDefinition(EventType.CUSTOM_BLOCK, name = "speedOf", result = CustomBlockResult.NUMBER, blocks = listOf(TimeBlock.Wait(), BlockDefinition.ResultNumber(NumberValue.Fixed(1f))))
        val code = guard(walk, withResult, EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("walk"))), EventDefinition(EventType.ROUTINE, routine = "patrol", blocks = listOf(BlockDefinition.WithActors("Guard"), BlockDefinition.CallBlock("walk"), BlockDefinition.End)))
        assertContains(code, "    private fun onEveryFrame(deltaTimeInMilliseconds: Int) {\n        // This Block takes time, so it only works in a routine, or in a custom Block a routine calls.\n")
        assertContains(code, "// A custom Block with a result works it out at once, so this Block, which takes time, doesn't work in it.")
        assertContains(code, "// A With Actors section goes through its Actors in one frame, so this Block, which takes time, doesn't work in it.")
        assertFalse("_speedOfBlock" in code)
    }

    @Test
    fun aFamilyDeclaresItsMembersInTheBaseAndAChildReplacesOnlyItsSteps() {
        val parent = ActorTypeDefinition("Animal", events = listOf(walk, patrol))
        val child = ActorTypeDefinition("Cat", parent = "Animal", events = listOf(walk.copy(blocks = listOf(TimeBlock.Wait(), BlockDefinition.RunParentEvent))))
        val parentCode = generate(parent, listOf(child))
        assertContains(parentCode, "    protected var _walkBlockStep = -1\n")
        assertContains(parentCode, "    protected fun walk(speed: Float) {\n")
        assertContains(parentCode, "    protected open fun _walkBlock(deltaTimeInMilliseconds: Int) {\n")
        val childCode = generate(child, listOf(parent))
        assertContains(childCode, "    override fun _walkBlock(deltaTimeInMilliseconds: Int) {\n")
        assertContains(childCode, "// A custom Block that takes time runs its own Blocks, never its parent's.")
        assertFalse("fun walk(" in childCode)
    }

    @Test
    fun aManagerTypesRunsInItsUpdateAndNoOtherTypeCallsIt() {
        val hud = ManagerTypeDefinition("Hud", events = listOf(walk, patrol))
        val code = ManagerTypeCodeGenerator.generateManagerType(hud, "com.example.game")
        assertContains(code, "    private fun walk(speed: Float) {\n")
        assertContains(code, "        _frame++\n")
        assertContains(code, "if (_run != _walkBlockRun) return\n")
        val caller = generate(
            ActorTypeDefinition("Guard", events = listOf(EventDefinition(EventType.ROUTINE, routine = "patrol", blocks = listOf(BlockDefinition.CallBlock("walk", manager = "Hud"))))),
        )
        assertFalse("hud.walk(" in caller.lowercase())
    }

    @Test
    fun aManagerTypesCallOfItsOwnByItsNameMakesTheCustomBlockItIsInTakeTimeToo() {
        val stroll = EventDefinition(EventType.CUSTOM_BLOCK, name = "stroll", blocks = listOf(BlockDefinition.CallBlock("walk", manager = "Hud"), log))
        val hud = ManagerTypeDefinition("Hud", events = listOf(walk, stroll, EventDefinition(EventType.ROUTINE, routine = "patrol", blocks = listOf(BlockDefinition.CallBlock("stroll")))))
        val code = ManagerTypeCodeGenerator.generateManagerType(hud, "com.example.game")
        assertContains(code, "    private fun _strollBlock(deltaTimeInMilliseconds: Int) {\n")
        assertContains(code, "                        _walkBlock(deltaTimeInMilliseconds)\n")
    }

    @Test
    fun aManagerTypeWorksOutWhichOfItsCustomBlocksTakeTimeOncePerDefinition() {
        val hud = ManagerTypeDefinition("Hud", events = listOf(walk))
        assertSame(hud.customBlocksTakingTime(emptySet()), hud.customBlocksTakingTime(emptySet()))
        assertEquals(setOf("walk"), hud.customBlocksTakingTime(emptySet()))
        assertEquals(emptySet(), hud.copy(events = listOf(walk.copy(blocks = listOf(log)))).customBlocksTakingTime(emptySet()))
    }

    @Test
    fun whichCustomBlocksTakeTimeFollowsTheWordsThatDo() {
        val glide = EventDefinition(EventType.CUSTOM_BLOCK, name = "glide", blocks = listOf(BlockDefinition.CallBlock("game.drift")))
        val hud = ManagerTypeDefinition("Hud", events = listOf(glide))
        val bird = ActorTypeDefinition("Bird", events = listOf(glide))
        val family = ActorTypeFamily(listOf(bird))
        val drifting = setOf("game.drift")
        listOf(drifting, emptySet(), HashSet(drifting)).forEach { words ->
            val expected = if (words.isEmpty()) emptySet() else setOf("glide")
            assertEquals(expected, hud.customBlocksTakingTime(words))
            assertEquals(expected, family.customBlocksTakingTimeOf("Bird", words))
        }
    }
}
