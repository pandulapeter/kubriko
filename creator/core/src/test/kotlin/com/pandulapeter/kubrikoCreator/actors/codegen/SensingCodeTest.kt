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
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class SensingCodeTest {
    private val dog = ActorTypeDefinition("Dog", properties = listOf(PropertyDefinition.Number("range", 50f)))
    private val animal = ActorTypeDefinition("Animal")
    private val cat = ActorTypeDefinition("Cat", parent = "Animal")

    private fun generate(definition: ActorTypeDefinition) = ActorTypeCodeGenerator.generateActorType(
        definition,
        "com.example.game",
        actorTypes = listOf(definition, animal, cat),
        knownActorTypeNames = listOf(definition.name, "Animal", "Cat"),
    )

    private fun everyFrame(vararg blocks: BlockDefinition) = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = blocks.toList()))

    @Test
    fun theDistanceToTheNearestOfATypeIsTheRegistrysAsTheDistanceConditionsIs() {
        val code = generate(dog.copy(events = everyFrame(BlockDefinition.SetNumber("range", NumberValue.DistanceTo("Animal")))))
        assertContains(code, "range = GeneratedActorTypes.distanceToNearestOf(_actorsOfType(\"Animal\"), \"Animal\", this)")
        assertFalse("_distanceTo(" in code, "Its own functions are declared only where a Block uses them.")
    }

    @Test
    fun theDirectionIsMeasuredTowardsTheNearestOfATypeInDegreesClockwiseFromTheRight() {
        val code = generate(dog.copy(events = everyFrame(BlockDefinition.MoveInDirection(direction = NumberValue.DirectionTo("Animal")))))
        assertContains(code, "_directionTo(GeneratedActorTypes.nearestActiveOf(_actorsOfType(\"Animal\"), \"Animal\", this))")
        assertContains(code, "    private fun _directionTo(other: Any?): Float {\n")
        assertContains(code, "val degrees = kotlin.math.atan2(offset.y.raw, offset.x.raw) * 57.29578f")
        assertContains(code, "return if (degrees < 0f) degrees + 360f else degrees")
    }

    @Test
    fun actorsNearAreCountedFromTheirClasssListLeavingOutTheActorItselfAndTheRemovedOnes() {
        val code = generate(dog.copy(events = everyFrame(BlockDefinition.SetNumber("range", NumberValue.ActorsWithin("Animal", NumberValue.Property("range"))))))
        assertContains(code, "range = _countWithin(_actorLists.of<AnimalBase>(\"AnimalBase\"), range) { _actor -> _actor.isRemoved }.toFloat()")
        assertContains(code, "if (actor === this || isRemoved(actor)) continue")
        assertContains(code, "if (offset.x.raw * offset.x.raw + offset.y.raw * offset.y.raw <= limit) count++")
    }

    @Test
    fun theOtherActorIsMeasuredWhereThereIsOneAndIsEndlesslyFarWhereThereIsNone() {
        val code = generate(
            dog.copy(
                events = listOf(
                    EventDefinition(EventType.COLLISION, otherActorType = "Cat", blocks = listOf(BlockDefinition.SetNumber("range", NumberValue.DistanceTo()))),
                    EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SetNumber("range", NumberValue.DirectionTo()))),
                ),
            ),
        )
        assertContains(code, "range = _distanceTo(other)")
        assertContains(code, "range = 0f")
    }

    @Test
    fun aWholeNumberOfANearestActorThatIsNotThereIsNoneRatherThanEndless() {
        val code = generate(
            dog.copy(
                events = everyFrame(
                    BlockDefinition.Repeat(NumberValue.DistanceTo("Animal")),
                    BlockDefinition.End,
                    BlockDefinition.Repeat(NumberValue.DistanceTo("Missing")),
                    BlockDefinition.End,
                    BlockDefinition.Repeat(NumberValue.DirectionTo("Animal")),
                    BlockDefinition.End,
                ),
            ),
        )
        assertContains(code, "repeat(GeneratedActorTypes.distanceToNearestOf(_actorsOfType(\"Animal\"), \"Animal\", this).let { if (it == Float.MAX_VALUE) 0 else it.toInt().coerceAtLeast(0) }) {")
        assertContains(code, "repeat(0) {")
        assertContains(code, "repeat(_directionTo(GeneratedActorTypes.nearestActiveOf(_actorsOfType(\"Animal\"), \"Animal\", this)).toInt().coerceAtLeast(0)) {")
        assertFalse("Float.MAX_VALUE.toInt()" in code)
    }

    @Test
    fun aComparisonReadsBothNumbers() {
        val code = generate(
            dog.copy(
                events = everyFrame(
                    BlockDefinition.If(ConditionDefinition.Compare(NumberValue.ActorsWithin("Cat", NumberValue.Fixed(300f)), Comparison.GREATER_OR_EQUAL, NumberValue.Fixed(2f))),
                    BlockDefinition.End,
                ),
            ),
        )
        assertContains(code, "if (_countWithin(_actorLists.of<Cat>(\"Cat\"), 300f) { _actor -> _actor.isRemoved }.toFloat() >= 2f) {")
    }

    @Test
    fun whatSensesNothingKnownIsEndlesslyFarOrNone() {
        val code = generate(
            dog.copy(
                events = everyFrame(
                    BlockDefinition.SetNumber("range", NumberValue.DistanceTo("Missing")),
                    BlockDefinition.SetNumber("range", NumberValue.ActorsWithin("")),
                ),
            ),
        )
        assertContains(code, "range = Float.MAX_VALUE")
        assertContains(code, "range = 0f")
        assertFalse("_actorLists" in code)
    }

    @Test
    fun aManagerTypeSensesNothingAndDeclaresNothingForIt() {
        val manager = ManagerTypeDefinition(
            "Game",
            properties = listOf(PropertyDefinition.Number("range", 0f)),
            events = everyFrame(
                BlockDefinition.SetNumber("range", NumberValue.DistanceTo("Animal")),
                BlockDefinition.SetNumber("range", NumberValue.ActorsWithin("Animal")),
            ),
        )
        val code = ManagerTypeCodeGenerator.generateManagerType(manager, "com.example.game", knownActorTypeNames = listOf("Animal", "Cat"))
        assertContains(code, "range = Float.MAX_VALUE")
        assertContains(code, "range = 0f")
        assertFalse("_actorLists" in code)
    }
}
