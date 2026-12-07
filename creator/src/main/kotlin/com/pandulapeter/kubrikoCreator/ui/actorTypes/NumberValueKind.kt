/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.Axis
import com.pandulapeter.kubrikoCreator.actors.NumberLimits
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * What a number field of a Block holds, as its menu offers the choice.
 */
internal enum class NumberValueKind {
    FIXED,
    RANDOM,
    RANDOM_WHOLE,
    PROPERTY,
    ITEM,
    COUNT,
    EDGE,
    BETWEEN_EDGES,
    RESULT,
    TIME_IN_STATE,
    DISTANCE_TO,
    DIRECTION_TO,
    ACTORS_WITHIN,
    ;

    /**
     * [value] turned into this kind, keeping what it can, within the [limits] of the field: a fixed number becomes a
     * random one between 0 and it, a random one becomes the number it starts from, rounded in a field that only takes
     * whole numbers, an edge becomes one end of a random number between it and the edge across, and the end it starts
     * from becomes an edge again. What has no number to keep starts from 0, or the closest number the field takes, and a
     * new random number spans at least 1 where the field leaves room for it. A new edge starts at the left or top edge, whichever [axis] the field is a
     * position on (the left one when it is neither). A new time in a state is [timeOwner]'s (the Actor's own, for null), and
     * a new value sensing an Actor senses what the one it replaces sensed, or [sensedType] (the other Actor, for null).
     */
    fun of(
        value: NumberValue,
        isWholeField: Boolean = false,
        axis: Axis? = null,
        limits: NumberLimits = NumberLimits.ANY,
        timeOwner: String? = null,
        sensedType: String? = null,
    ): NumberValue = when (this) {
        FIXED -> when (value) {
            is NumberValue.Fixed -> value
            is NumberValue.Random -> NumberValue.Fixed(limits.clamp(if (isWholeField) value.from.roundToInt().toFloat() else value.from))
            is NumberValue.Property, is NumberValue.Item, is NumberValue.Count, is NumberValue.Edge, is NumberValue.BetweenEdges, is NumberValue.Result, is NumberValue.TimeInState, is NumberValue.Sensing -> NumberValue.Fixed(limits.clamp(0f))
        }
        RANDOM, RANDOM_WHOLE -> when (value) {
            is NumberValue.Fixed -> if (value.value == 0f) {
                limits.newRandom(from = 0f, to = 1f, isWhole = this == RANDOM_WHOLE)
            } else {
                limits.newRandom(from = min(0f, value.value), to = max(0f, value.value), isWhole = this == RANDOM_WHOLE)
            }
            is NumberValue.Random -> value.copy(from = limits.clamp(value.from), to = limits.clamp(value.to), isWhole = this == RANDOM_WHOLE)
            is NumberValue.Property, is NumberValue.Item, is NumberValue.Count, is NumberValue.Edge, is NumberValue.BetweenEdges, is NumberValue.Result, is NumberValue.TimeInState, is NumberValue.Sensing -> limits.newRandom(from = 0f, to = 1f, isWhole = this == RANDOM_WHOLE)
        }
        PROPERTY -> value as? NumberValue.Property ?: NumberValue.Property()
        ITEM -> value as? NumberValue.Item ?: NumberValue.Item()
        COUNT -> value as? NumberValue.Count ?: NumberValue.Count()
        EDGE -> when (value) {
            is NumberValue.Edge -> value
            is NumberValue.BetweenEdges -> NumberValue.Edge(value.from, value.fromOffset)
            is NumberValue.Fixed, is NumberValue.Random, is NumberValue.Property, is NumberValue.Item, is NumberValue.Count, is NumberValue.Result, is NumberValue.TimeInState, is NumberValue.Sensing -> NumberValue.Edge(SceneEdge.firstOf(axis ?: Axis.HORIZONTAL))
        }
        BETWEEN_EDGES -> when (value) {
            is NumberValue.BetweenEdges -> value
            is NumberValue.Edge -> NumberValue.BetweenEdges(from = value.edge, fromOffset = value.offset, to = value.edge.opposite)
            is NumberValue.Fixed, is NumberValue.Random, is NumberValue.Property, is NumberValue.Item, is NumberValue.Count, is NumberValue.Result, is NumberValue.TimeInState, is NumberValue.Sensing -> SceneEdge.firstOf(axis ?: Axis.HORIZONTAL).let { NumberValue.BetweenEdges(from = it, to = it.opposite) }
        }
        RESULT -> value as? NumberValue.Result ?: NumberValue.Result()
        TIME_IN_STATE -> value as? NumberValue.TimeInState ?: NumberValue.TimeInState(timeOwner)
        DISTANCE_TO -> value as? NumberValue.DistanceTo ?: NumberValue.DistanceTo(sensedTypeOf(value, sensedType))
        DIRECTION_TO -> value as? NumberValue.DirectionTo ?: NumberValue.DirectionTo(sensedTypeOf(value, sensedType))
        ACTORS_WITHIN -> value as? NumberValue.ActorsWithin ?: NumberValue.ActorsWithin(sensedTypeOf(value, sensedType).orEmpty())
    }

    private fun sensedTypeOf(value: NumberValue, sensedType: String?) = if (value is NumberValue.Sensing) value.sensedType?.ifEmpty { null } ?: sensedType else sensedType

    companion object {

        /**
         * The kinds a field offers: one that only takes whole numbers draws whole numbers anyway, so it offers one random
         * kind, and counts things rather than placing them, so it offers no edges, and neither does one that is no
         * position (a direction or a speed); one that already holds an edge still shows it. One read on every frame (the
         * speed of Move with keys) offers no random kind, since it would change on every frame, and one a text's condition
         * compares with offers neither a custom Block's result nor a time in a state, which aren't Compose state. One with no
         * Actor whose time in its state it could read ([offersTimeInState] false, in a Manager type without another Actor)
         * doesn't offer that, and one that can't sense ([offersSensing] false: in a Manager type, or a text's condition,
         * which follows only Compose state) offers no distance, direction, or count of Actors near, and a whole field only the
         * count, since a distance or a direction makes no count or position.
         */
        fun offeredBy(
            isWholeField: Boolean,
            offersEdges: Boolean = true,
            offersRandom: Boolean = true,
            offersResults: Boolean = true,
            offersTimeInState: Boolean = true,
            offersSensing: Boolean = true,
        ) = when {
            isWholeField -> listOf(FIXED, RANDOM, PROPERTY, ITEM, COUNT, RESULT, TIME_IN_STATE, ACTORS_WITHIN)
            offersEdges -> entries
            else -> listOf(FIXED, RANDOM, RANDOM_WHOLE, PROPERTY, ITEM, COUNT, RESULT, TIME_IN_STATE) + SENSING
        }.filter {
            (offersRandom || (it != RANDOM && it != RANDOM_WHOLE)) && (offersResults || (it != RESULT && it != TIME_IN_STATE && it !in SENSING)) &&
                (offersTimeInState || it != TIME_IN_STATE) && (offersSensing || it !in SENSING)
        }

        private val SENSING = listOf(DISTANCE_TO, DIRECTION_TO, ACTORS_WITHIN)

        fun of(value: NumberValue, isWholeField: Boolean) = when (value) {
            is NumberValue.Fixed -> FIXED
            is NumberValue.Random -> if (value.isWhole && !isWholeField) RANDOM_WHOLE else RANDOM
            is NumberValue.Property -> PROPERTY
            is NumberValue.Item -> ITEM
            is NumberValue.Count -> COUNT
            is NumberValue.Edge -> EDGE
            is NumberValue.BetweenEdges -> BETWEEN_EDGES
            is NumberValue.Result -> RESULT
            is NumberValue.TimeInState -> TIME_IN_STATE
            is NumberValue.DistanceTo -> DISTANCE_TO
            is NumberValue.DirectionTo -> DIRECTION_TO
            is NumberValue.ActorsWithin -> ACTORS_WITHIN
        }
    }
}

/**
 * A random number from [from] up to [to], each the closest number these limits take, and 1 apart when that leaves them
 * the same number, so a new random number always varies where the limits leave room for it.
 */
private fun NumberLimits.newRandom(from: Float, to: Float, isWhole: Boolean): NumberValue.Random {
    val clampedFrom = clamp(from)
    val clampedTo = clamp(to)
    return when {
        clampedFrom != clampedTo -> NumberValue.Random(from = clampedFrom, to = clampedTo, isWhole = isWhole)
        clamp(clampedFrom + 1f) != clampedFrom -> NumberValue.Random(from = clampedFrom, to = clamp(clampedFrom + 1f), isWhole = isWhole)
        else -> NumberValue.Random(from = clamp(clampedTo - 1f), to = clampedTo, isWhole = isWhole)
    }
}
