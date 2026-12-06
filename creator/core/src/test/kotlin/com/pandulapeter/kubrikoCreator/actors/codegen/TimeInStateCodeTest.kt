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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TimeInStateCodeTest {
    private fun generate(definition: ActorTypeDefinition, others: List<ActorTypeDefinition> = emptyList()) =
        ActorTypeCodeGenerator.generateActorType(definition, "com.example.game", actorTypes = listOf(definition) + others, knownActorTypeNames = (listOf(definition) + others).map { it.name })

    private fun readingTime(vararg blocks: BlockDefinition) = EventDefinition(EventType.EVERY_FRAME, blocks = blocks.toList())

    @Test
    fun anActorReadingItsOwnTimeCountsItInSecondsAndStartsItAgainOnEverySwitch() {
        val code = generate(
            ActorTypeDefinition(
                "Dog",
                states = listOf("idle", "running"),
                events = listOf(readingTime(BlockDefinition.SetVelocity(x = NumberValue.TimeInState()), BlockDefinition.SwitchState("running"))),
            ),
        )
        assertContains(code, "    var _timeInState = 0L\n        private set\n")
        assertContains(code, "        _timeInState += deltaTimeInMilliseconds\n")
        assertContains(code, "        currentState = state\n        _timeInState = 0L\n")
        assertContains(code, "(_timeInState / 1000f)")
    }

    @Test
    fun aTypeWithoutStatesReadsNothingAndCountsNothing() {
        val code = generate(ActorTypeDefinition("Dog", events = listOf(readingTime(BlockDefinition.SetVelocity(x = NumberValue.TimeInState())))))
        assertFalse("_timeInState" in code)
        assertContains(code, "0f")
    }

    @Test
    fun aTypeWhoseTimeNoBlockReadsCountsNothing() {
        val code = generate(ActorTypeDefinition("Dog", states = listOf("idle", "running"), events = listOf(readingTime(BlockDefinition.SwitchState("running")))))
        assertFalse("_timeInState" in code)
    }

    @Test
    fun theOtherActorsTimeIsReadThroughItsClassAndCountedByItsFamilyThoughOnlyAnotherTypeReadsIt() {
        val animal = ActorTypeDefinition("Animal", states = listOf("idle"))
        val dog = ActorTypeDefinition("Dog", parent = "Animal")
        val stone = ActorTypeDefinition("Stone")
        val hunter = ActorTypeDefinition(
            "Hunter",
            events = listOf(
                readingTime(
                    BlockDefinition.WithActors("Animal"),
                    BlockDefinition.SetVelocity(x = NumberValue.TimeInState("Dog")),
                    BlockDefinition.SetVelocity(y = NumberValue.TimeInState("Animal")),
                    BlockDefinition.If(ConditionDefinition.Number("speed", value = NumberValue.TimeInState("Stone"))),
                    BlockDefinition.End,
                    BlockDefinition.End,
                ),
            ),
        )
        val types = listOf(animal, dog, stone)
        val code = generate(hunter, types)
        assertContains(code, "(if (other is Dog) other._timeInState / 1000f else 0f)")
        assertContains(code, "(other._timeInState / 1000f)")
        val animalCode = generate(animal, listOf(dog, stone, hunter))
        assertContains(animalCode, "_timeInState += deltaTimeInMilliseconds")
        assertContains(animalCode, "override val isAlwaysActive = true", message = "Far outside the screen too, so the time keeps counting there.")
        assertFalse("_timeInState" in generate(stone, listOf(animal, dog, hunter)))
    }

    @Test
    fun theTimeIsCountedBeforeAnythingSwitchesTheStateSoAStateEnteredThisFrameReadsZero() {
        val code = generate(
            ActorTypeDefinition(
                "Dog",
                states = listOf("idle", "running"),
                events = listOf(
                    EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.StartTimer(timer = "rest"))),
                    EventDefinition(EventType.TIMER_FINISHED, timer = "rest", blocks = listOf(BlockDefinition.SwitchState("running"))),
                    readingTime(BlockDefinition.SetVelocity(x = NumberValue.TimeInState())),
                ),
            ),
        )
        val update = code.substringAfter("override fun update(deltaTimeInMilliseconds: Int) {")
        assertTrue(update.indexOf("_timeInState += deltaTimeInMilliseconds") in 0 until update.indexOf("onRestFinished"), update)
    }
}
