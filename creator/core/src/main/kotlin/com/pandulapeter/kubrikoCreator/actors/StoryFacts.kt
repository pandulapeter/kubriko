/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import kotlin.math.ceil
import kotlin.math.floor

/**
 * What the Properties of a storyline are as one of its beats starts, for playing the game from there: what the beat says
 * ([EventDefinition.startingFacts]), or else what follows from the beats before it.
 *
 * @param facts The Properties as they are then, each starting as its value.
 * @param unknownBeats The beats before it waiting for something that can't be told from here, so [facts] may lack what they change.
 */
public data class StoryFacts(
    val facts: List<PropertyDefinition>,
    val unknownBeats: List<String>,
) {
    public companion object {

        /**
         * The facts [storyline] has at [beat].
         */
        public fun at(beat: String, storyline: ManagerTypeDefinition): StoryFacts {
            val own = storyline.events.firstOrNull { it.trigger.beat == beat }?.startingFacts ?: return before(beat, storyline)
            return StoryFacts(storyline.properties.map { it.valueAmong(own) }, unknownBeats = emptyList())
        }

        /**
         * The facts the beats of [storyline] before [beat] leave, each past what it waits for: a comparison with a constant sets the
         * nearest value it is true of, and a custom Event needs nothing. One saying what the facts are itself is where they start
         * from.
         */
        public fun before(beat: String, storyline: ManagerTypeDefinition): StoryFacts {
            val beats = storyline.events.filter { it.trigger.beat != null }.takeWhile { it.trigger.beat != beat }
            val lastKnown = beats.indexOfLast { it.startingFacts != null }
            val facts = storyline.properties.associateByTo(LinkedHashMap()) { it.name }
            if (lastKnown >= 0) storyline.properties.forEach { facts[it.name] = it.valueAmong(beats[lastKnown].startingFacts.orEmpty()) }
            val unknown = beats.drop(lastKnown.coerceAtLeast(0)).filterNot { event ->
                event.passedConditions().map { satisfy(it, facts, storyline.name) }.all { it }
            }
            return StoryFacts(facts.values.toList(), unknown.map { it.name.orEmpty() })
        }

        /**
         * What [this] beat has waited for once it is over, outside its sections.
         */
        private fun EventDefinition.passedConditions(): List<ConditionDefinition> {
            val nesting = BlockNesting.of(blocks).first
            return blocks.filterIndexed { index, _ -> nesting[index].depth == 0 }.filterIsInstance<TimeBlock.WaitUntil>().map { it.condition }
        }

        /**
         * Changes [facts] so that [condition] is true, returning whether it could.
         */
        private fun satisfy(condition: ConditionDefinition, facts: MutableMap<String, PropertyDefinition>, storyline: String): Boolean = when (condition) {
            is ConditionDefinition.Number -> (condition.value as? NumberValue.Fixed)?.let { value ->
                facts.change<PropertyDefinition.Number>(condition.property, condition.manager, storyline) { it.copy(initialValue = condition.comparison.nearest(it.initialValue, value.value)) }
            } == true
            is ConditionDefinition.Text -> (condition.value as? TextValue.Fixed)?.let { value ->
                facts.change<PropertyDefinition.Text>(condition.property, condition.manager, storyline) { property ->
                    property.takeIf { (it.initialValue == value.text) == condition.isEqual } ?: property.copy(initialValue = value.text).takeIf { condition.isEqual }
                }
            } == true
            is ConditionDefinition.Toggle -> (condition.isOn as? ToggleValue.Fixed)?.let { value ->
                facts.change<PropertyDefinition.Toggle>(condition.property, condition.manager, storyline) { it.copy(initialValue = value.isOn) }
            } == true
            is ConditionDefinition.Combined -> if (condition.isAll) condition.conditions.map { satisfy(it, facts, storyline) }.all { it } else condition.conditions.any { satisfy(it, facts, storyline) }
            else -> false
        }

        private inline fun <reified T : PropertyDefinition> MutableMap<String, PropertyDefinition>.change(name: String, manager: String?, storyline: String, edit: (T) -> T?): Boolean {
            if (manager != null && manager != storyline) return false
            this[name] = edit(this[name] as? T ?: return false) ?: return false
            return true
        }

        /**
         * The value nearest to [current] that [this] comparison with [value] is true of, by whole steps, as most facts count something.
         */
        private fun Comparison.nearest(current: Float, value: Float): Float = when (this) {
            Comparison.LESS -> if (current < value) current else ceil(value) - 1f
            Comparison.LESS_OR_EQUAL -> minOf(current, value)
            Comparison.EQUAL -> value
            Comparison.NOT_EQUAL -> if (current != value) current else value + 1f
            Comparison.GREATER_OR_EQUAL -> maxOf(current, value)
            Comparison.GREATER -> if (current > value) current else floor(value) + 1f
        }

        private fun PropertyDefinition.valueAmong(facts: List<PropertyDefinition>) = facts.firstOrNull { it.name == name && it::class == this::class } ?: this
    }
}
