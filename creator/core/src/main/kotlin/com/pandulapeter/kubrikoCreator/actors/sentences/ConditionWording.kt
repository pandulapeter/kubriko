/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.Axis
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.foundation.Phrase

/**
 * Words what if Blocks and texts check, for [SentenceWriter].
 */
internal class ConditionWording(private val values: ValueWording) {

    fun of(condition: ConditionDefinition): Phrase = with(condition) {
        when (this) {
            is ConditionDefinition.Number -> comparison.phrase(values.named(property, manager), values.of(value))
            is ConditionDefinition.Text -> Phrase.Of(if (isEqual) ConditionPhrase.SAME else ConditionPhrase.NOT_SAME, values.named(property, manager), values.of(value))
            is ConditionDefinition.Toggle -> when (val value = isOn) {
                is ToggleValue.Fixed -> Phrase.Of(if (value.isOn) ConditionPhrase.ON else ConditionPhrase.OFF, values.named(property, manager))
                is ToggleValue.Property -> Phrase.Of(ConditionPhrase.ALIKE, values.named(property, manager), values.of(value))
            }
            is ConditionDefinition.NumberList -> Phrase.Of(if (isHeld) ConditionPhrase.HOLDS else ConditionPhrase.HOLDS_NOT, values.named(property, manager), values.of(value))
            is ConditionDefinition.TextList -> Phrase.Of(if (isHeld) ConditionPhrase.HOLDS else ConditionPhrase.HOLDS_NOT, values.named(property, manager), values.of(value))
            is ConditionDefinition.ListCount -> comparison.phrase(Phrase.Of(ValuePhrase.COUNT, values.named(property, manager)), values.of(value))
            is ConditionDefinition.KeyHeld -> Phrase.Of(if (isHeld) ConditionPhrase.HELD else ConditionPhrase.NOT_HELD, values.of(key))
            is ConditionDefinition.Velocity -> comparison.phrase(Phrase.Of(if (axis == Axis.HORIZONTAL) ValuePhrase.HORIZONTAL_VELOCITY else ValuePhrase.VERTICAL_VELOCITY), values.of(value))
            is ConditionDefinition.ActorCount -> comparison.phrase(Phrase.Of(ValuePhrase.ACTOR_COUNT, values.named(actorType)), values.of(value))
            is ConditionDefinition.Distance -> comparison.phrase(Phrase.Of(ValuePhrase.DISTANCE, values.of(actorType)), values.of(value))
            is ConditionDefinition.CanSee -> sight(this)
            is ConditionDefinition.Compare -> comparison.phrase(values.of(value), values.of(to))
            is ConditionDefinition.Chance -> Phrase.Of(ConditionPhrase.CHANCE, values.of(percent))
            is ConditionDefinition.Paused -> Phrase.Of(if (isPaused) ConditionPhrase.PAUSED else ConditionPhrase.NOT_PAUSED)
            is ConditionDefinition.LostActor -> Phrase.Of(if (isLost) ConditionPhrase.LOST else ConditionPhrase.NOT_LOST)
            is ConditionDefinition.Result -> result(this)
            is ConditionDefinition.InState -> when (val type = actorType) {
                null -> Phrase.Of(if (isIn) ConditionPhrase.IN_STATE else ConditionPhrase.NOT_IN_STATE, values.named(state))
                else -> Phrase.Of(if (isIn) ConditionPhrase.OTHER_IN_STATE else ConditionPhrase.OTHER_NOT_IN_STATE, values.named(type), values.named(state))
            }
            is ConditionDefinition.Combined -> joined(conditions.map(::combined), isAll)
        }
    }

    private fun combined(condition: ConditionDefinition) =
        of(condition).let { if (condition is ConditionDefinition.Combined && condition.conditions.size > 1) Phrase.Of(ConditionPhrase.GROUPED, it) else it }

    /**
     * A custom Block with a sentence is that sentence, so `it is night` is never `it is night is on`.
     */
    private fun result(condition: ConditionDefinition.Result): Phrase {
        val sentence = values.sentenceOf(condition)
        return when {
            sentence == null -> Phrase.Of(if (condition.isOn) ConditionPhrase.ON else ConditionPhrase.OFF, Phrase.Of(ValuePhrase.RESULT, values.nameOf(condition)))
            condition.isOn -> sentence
            else -> Phrase.Of(ConditionPhrase.NOT_SO, sentence)
        }
    }

    private fun sight(condition: ConditionDefinition.CanSee): Phrase = with(condition) {
        val seen = if (angle == NumberValue.Fixed(FULL_TURN)) {
            Phrase.Of(ConditionPhrase.CAN_SEE, values.named(actorType), values.of(distance))
        } else {
            Phrase.Of(ConditionPhrase.CAN_SEE_ANGLE, values.named(actorType), values.of(distance), values.of(angle), values.of(facing))
        }
        if (blockedBy.isEmpty()) seen else Phrase.Of(ConditionPhrase.SIGHT_BLOCKED, seen, joined(blockedBy.map { values.named(it) }, isAll = false))
    }
}

/**
 * What comparing two numbers this way reads as.
 */
internal val Comparison.wording: ConditionPhrase
    get() = when (this) {
        Comparison.LESS -> ConditionPhrase.LESS
        Comparison.LESS_OR_EQUAL -> ConditionPhrase.AT_MOST
        Comparison.EQUAL -> ConditionPhrase.SAME
        Comparison.NOT_EQUAL -> ConditionPhrase.NOT_SAME
        Comparison.GREATER_OR_EQUAL -> ConditionPhrase.AT_LEAST
        Comparison.GREATER -> ConditionPhrase.MORE
    }

private fun Comparison.phrase(value: Phrase, to: Phrase): Phrase = Phrase.Of(wording, value, to)

private const val FULL_TURN = 360f
