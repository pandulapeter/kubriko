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

import com.pandulapeter.kubrikoCreator.foundation.Phrase
import kotlin.math.absoluteValue

/**
 * What this condition checks, as the rest of a sentence starting with "if": `hp is at most 20`, or `the distance to the
 * nearest Actor of Goblin is less than 300`. What isn't chosen yet is `…`, and what a custom Block's result is worked out
 * from is left out.
 *
 * @param keyName What a key is called.
 */
public fun ConditionDefinition.sentence(keyName: (KeyChoice) -> String = KeyChoice::composeKeyName): Phrase = when (this) {
    is ConditionDefinition.Number -> comparison.phrase(named(property, manager), value.phrase())
    is ConditionDefinition.Text -> Phrase.Of(if (isEqual) ConditionPhrase.SAME else ConditionPhrase.NOT_SAME, named(property, manager), value.phrase())
    is ConditionDefinition.Toggle -> when (val value = isOn) {
        is ToggleValue.Fixed -> Phrase.Of(if (value.isOn) ConditionPhrase.ON else ConditionPhrase.OFF, named(property, manager))
        is ToggleValue.Property -> Phrase.Of(ConditionPhrase.ALIKE, named(property, manager), named(value.property, value.manager))
    }
    is ConditionDefinition.NumberList -> Phrase.Of(if (isHeld) ConditionPhrase.HOLDS else ConditionPhrase.HOLDS_NOT, named(property, manager), value.phrase())
    is ConditionDefinition.TextList -> Phrase.Of(if (isHeld) ConditionPhrase.HOLDS else ConditionPhrase.HOLDS_NOT, named(property, manager), value.phrase())
    is ConditionDefinition.ListCount -> comparison.phrase(Phrase.Of(ConditionPhrase.COUNT, named(property, manager)), value.phrase())
    is ConditionDefinition.KeyHeld -> Phrase.Of(
        if (isHeld) ConditionPhrase.HELD else ConditionPhrase.NOT_HELD,
        when (val key = key) {
            is KeyValue.Fixed -> Phrase.Name(keyName(key.key))
            is KeyValue.Property -> named(key.property, key.manager)
        },
    )
    is ConditionDefinition.Velocity -> comparison.phrase(
        Phrase.Of(if (axis == Axis.HORIZONTAL) ConditionPhrase.HORIZONTAL_VELOCITY else ConditionPhrase.VERTICAL_VELOCITY),
        value.phrase(),
    )
    is ConditionDefinition.ActorCount -> comparison.phrase(Phrase.Of(ConditionPhrase.ACTOR_COUNT, named(actorType)), value.phrase())
    is ConditionDefinition.Distance -> comparison.phrase(Phrase.Of(ConditionPhrase.DISTANCE, actorType.phrase()), value.phrase())
    is ConditionDefinition.CanSee -> sightPhrase()
    is ConditionDefinition.Compare -> comparison.phrase(value.phrase(), to.phrase())
    is ConditionDefinition.Chance -> Phrase.Of(ConditionPhrase.CHANCE, percent.phrase())
    is ConditionDefinition.Paused -> Phrase.Of(if (isPaused) ConditionPhrase.PAUSED else ConditionPhrase.NOT_PAUSED)
    is ConditionDefinition.LostActor -> Phrase.Of(if (isLost) ConditionPhrase.LOST else ConditionPhrase.NOT_LOST)
    is ConditionDefinition.Result -> Phrase.Of(if (isOn) ConditionPhrase.ON else ConditionPhrase.OFF, resultPhrase())
    is ConditionDefinition.InState -> when (val type = actorType) {
        null -> Phrase.Of(if (isIn) ConditionPhrase.IN_STATE else ConditionPhrase.NOT_IN_STATE, named(state))
        else -> Phrase.Of(if (isIn) ConditionPhrase.OTHER_IN_STATE else ConditionPhrase.OTHER_NOT_IN_STATE, named(type), named(state))
    }
    is ConditionDefinition.Combined -> joined(
        phrases = conditions.map { condition -> condition.sentence(keyName).let { if (condition is ConditionDefinition.Combined && condition.conditions.size > 1) Phrase.Of(ConditionPhrase.GROUPED, it) else it } },
        ofTwo = if (isAll) ConditionPhrase.AND else ConditionPhrase.OR,
        last = if (isAll) ConditionPhrase.LAST_AND else ConditionPhrase.LAST_OR,
    )
}

private fun ConditionDefinition.CanSee.sightPhrase(): Phrase {
    val seen = if (angle == NumberValue.Fixed(FULL_TURN)) {
        Phrase.Of(ConditionPhrase.CAN_SEE, named(actorType), distance.phrase())
    } else {
        Phrase.Of(ConditionPhrase.CAN_SEE_ANGLE, named(actorType), distance.phrase(), angle.phrase(), facing.phrase())
    }
    return if (blockedBy.isEmpty()) seen else Phrase.Of(ConditionPhrase.SIGHT_BLOCKED, seen, joined(blockedBy.map(::named), ConditionPhrase.OR, ConditionPhrase.LAST_OR))
}

private fun joined(phrases: List<Phrase>, ofTwo: ConditionPhrase, last: ConditionPhrase): Phrase = when (phrases.size) {
    0 -> Phrase.Of(ConditionPhrase.NOTHING)
    1 -> phrases.single()
    2 -> Phrase.Of(ofTwo, phrases)
    else -> Phrase.Of(last, phrases.dropLast(1).reduce { listed, next -> Phrase.Of(ConditionPhrase.LISTED, listed, next) }, phrases.last())
}

private fun Comparison.phrase(value: Phrase, to: Phrase): Phrase = Phrase.Of(
    when (this) {
        Comparison.LESS -> ConditionPhrase.LESS
        Comparison.LESS_OR_EQUAL -> ConditionPhrase.AT_MOST
        Comparison.EQUAL -> ConditionPhrase.SAME
        Comparison.NOT_EQUAL -> ConditionPhrase.NOT_SAME
        Comparison.GREATER_OR_EQUAL -> ConditionPhrase.AT_LEAST
        Comparison.GREATER -> ConditionPhrase.MORE
    },
    value,
    to,
)

private fun NumberValue.phrase(): Phrase = when (this) {
    is NumberValue.Fixed -> number(value)
    is NumberValue.Random -> Phrase.Of(if (isWhole) ConditionPhrase.RANDOM_WHOLE else ConditionPhrase.RANDOM, number(from), number(to))
    is NumberValue.Property -> named(property, manager)
    is NumberValue.Item -> Phrase.Of(ConditionPhrase.ITEM, named(property, manager), position.phrase())
    is NumberValue.Count -> Phrase.Of(ConditionPhrase.COUNT, named(property, manager))
    is NumberValue.Edge -> edge.phrase(offset)
    is NumberValue.BetweenEdges -> Phrase.Of(ConditionPhrase.RANDOM, from.phrase(fromOffset), to.phrase(toOffset))
    is NumberValue.Result -> resultPhrase()
    is NumberValue.TimeInState -> Phrase.Of(if (actorType == null) ConditionPhrase.TIME_IN_STATE else ConditionPhrase.TIME_IN_STATE_OF_OTHER)
    is NumberValue.DistanceTo -> actorType?.let { Phrase.Of(ConditionPhrase.DISTANCE, named(it)) } ?: Phrase.Of(ConditionPhrase.DISTANCE_TO_OTHER)
    is NumberValue.DirectionTo -> actorType?.let { Phrase.Of(ConditionPhrase.DIRECTION, named(it)) } ?: Phrase.Of(ConditionPhrase.DIRECTION_TO_OTHER)
    is NumberValue.ActorsWithin -> Phrase.Of(ConditionPhrase.ACTORS_WITHIN, named(actorType), distance.phrase())
}

/**
 * What this text is, as a condition's sentence names it ([sentence]).
 */
public fun TextValue.phrase(): Phrase = when (this) {
    is TextValue.Fixed -> Phrase.Of(ConditionPhrase.QUOTED, Phrase.Name(text))
    is TextValue.Property -> named(property, manager)
    is TextValue.Item -> Phrase.Of(ConditionPhrase.ITEM, named(property, manager), position.phrase())
    is TextValue.Result -> resultPhrase()
    TextValue.Offered -> Phrase.Of(ConditionPhrase.OFFERED)
}

private fun ActorTypeValue.phrase(): Phrase = when (this) {
    is ActorTypeValue.Fixed -> named(name)
    is ActorTypeValue.Property -> named(property, manager)
}

private fun SceneEdge.phrase(offset: Float): Phrase {
    val edge = Phrase.Of(
        when (this) {
            SceneEdge.LEFT -> ConditionPhrase.LEFT_EDGE
            SceneEdge.RIGHT -> ConditionPhrase.RIGHT_EDGE
            SceneEdge.TOP -> ConditionPhrase.TOP_EDGE
            SceneEdge.BOTTOM -> ConditionPhrase.BOTTOM_EDGE
        },
    )
    return if (offset == 0f) edge else Phrase.Of(if (offset > 0f) ConditionPhrase.PLUS else ConditionPhrase.MINUS, edge, number(offset.absoluteValue))
}

/**
 * The result of the custom Block called, one written in Kotlin by its own name rather than its full one.
 */
private fun CallsCustomBlock.resultPhrase(): Phrase = Phrase.Of(ConditionPhrase.RESULT, named(block.substringAfterLast('.')))

private fun named(name: String, owner: String? = null): Phrase = Phrase.Name(name.ifEmpty { "…" }).let { if (owner == null) it else Phrase.Of(ConditionPhrase.OF_OWNER, it, named(owner)) }

private fun number(value: Float): Phrase = Phrase.Name(if (value == value.toLong().toFloat()) value.toLong().toString() else value.toString())

private const val FULL_TURN = 360f
