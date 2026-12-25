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

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.actors.propertyReference
import com.pandulapeter.kubrikoCreator.actors.readsEdges
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The Kotlin expressions of the numbers Blocks take ([NumberValue]). Each is one operand that needs no parentheses around
 * it, so it can stand before `.sceneUnit` or beside an operator, and none allocates. Random numbers all come from the one
 * [ManagerTypeCodeGenerator.RANDOM_FIELD] of the wiring, which a test can seed, and edges from the edge functions of
 * [ScenesCodeGenerator.SCENES_NAME].
 */
internal object NumberValueCode {

    const val RANDOM = "${ManagerTypeCodeGenerator.WIRING_NAME}.${ManagerTypeCodeGenerator.RANDOM_FIELD}"
    private const val SCENES = BlockCodeGenerator.SCENES_FIELD

    /**
     * [value] as a `Float`. A Property that doesn't exist (renamed, deleted, or not chosen yet), and a custom Block's
     * result that doesn't, reads as 0, so that the generated code always compiles.
     */
    fun float(value: NumberValue, scope: BlockScope): String = when (value) {
        is NumberValue.Fixed -> BlockCodeGenerator.floatLiteral(value.value)
        is NumberValue.Random -> {
            val from = min(value.from, value.to)
            val to = max(value.from, value.to)
            when {
                value.isWhole -> wholeRange(from, to).let { range -> if (range.first == range.last) BlockCodeGenerator.floatLiteral(range.first.toFloat()) else "${wholeRandom(range)}.toFloat()" }
                from == to -> BlockCodeGenerator.floatLiteral(from)
                else -> "($RANDOM.nextFloat() * ${BlockCodeGenerator.floatLiteral(to - from)} ${if (from < 0f) "-" else "+"} ${BlockCodeGenerator.floatLiteral(abs(from))})"
            }
        }
        is NumberValue.Property -> propertyOf(value, scope) ?: "0f"
        is NumberValue.Item -> ListCode.item(value, scope)
        is NumberValue.Count -> ListCode.count(value, scope)?.let { "$it.toFloat()" } ?: "0f"
        is NumberValue.Edge -> edgeOf(value.edge).let { edge -> if (value.offset == 0f) edge else "($edge ${if (value.offset < 0f) "-" else "+"} ${BlockCodeGenerator.floatLiteral(abs(value.offset))})" }
        is NumberValue.Result -> CustomBlockCallCode.expressionOf(value, scope) ?: CustomBlockCallCode.defaultOf(CustomBlockResult.NUMBER)
        is NumberValue.BetweenEdges -> "$SCENES.randomBetweenEdges(${ScenesCodeGenerator.edgeConstantOf(value.from)}, ${BlockCodeGenerator.floatLiteral(value.fromOffset)}, " +
            "${ScenesCodeGenerator.edgeConstantOf(value.to)}, ${BlockCodeGenerator.floatLiteral(value.toOffset)})"
        is NumberValue.TimeInState -> TimeInStateCode.float(value, scope)
        is NumberValue.Sensing -> SensingCode.float(value, scope)
    }

    /**
     * [value] as an `Int` of at least [minimum]: a fraction is dropped, and a random number is drawn from the whole numbers
     * between its two, both included.
     */
    fun whole(value: NumberValue, scope: BlockScope, minimum: Int = 0): String = when (value) {
        is NumberValue.Fixed -> value.value.toInt().coerceAtLeast(minimum).toString()
        is NumberValue.Random -> {
            val from = max(min(value.from, value.to), minimum.toFloat())
            val to = max(value.from, value.to)
            wholeRange(from, to).let { range -> if (range.first == range.last) range.first.toString() else wholeRandom(range) }
        }
        is NumberValue.Property -> propertyOf(value, scope)?.let { "$it.toInt().coerceAtLeast($minimum)" } ?: minimum.toString()
        is NumberValue.Count -> (ListCode.count(value, scope) ?: "0").let { if (minimum > 0) "$it.coerceAtLeast($minimum)" else it }
        is NumberValue.Sensing -> SensingCode.whole(value, scope, minimum)
        is NumberValue.Item, is NumberValue.Edge, is NumberValue.BetweenEdges, is NumberValue.Result, is NumberValue.TimeInState -> "${float(value, scope)}.toInt().coerceAtLeast($minimum)"
    }

    /**
     * [value] in scene units.
     */
    fun sceneUnit(value: NumberValue, scope: BlockScope) = float(value, scope) + ".sceneUnit"

    /**
     * [seconds] in milliseconds: worked out here when they are fixed, and through `toInt` otherwise, which turns a Property
     * that became NaN into no time rather than throwing.
     */
    fun milliseconds(seconds: NumberValue, scope: BlockScope): String = if (seconds is NumberValue.Fixed) {
        (if (seconds.value.isFinite()) (seconds.value * 1000).roundToInt() else 0).toString()
    } else {
        "(${float(seconds, scope)} * 1000f).toInt()"
    }

    /**
     * [seconds] in milliseconds less [elapsed] (an `Int` expression that is never negative), never below 0, and with no
     * number, however large, wrapping around.
     */
    fun millisecondsLess(seconds: NumberValue, elapsed: String, scope: BlockScope): String = if (seconds is NumberValue.Fixed) {
        val milliseconds = if (seconds.value.isFinite()) (seconds.value * 1000).roundToInt() else 0
        if (milliseconds > 0) "($milliseconds - $elapsed).coerceAtLeast(0)" else "0"
    } else {
        "(${float(seconds, scope)} * 1000f - $elapsed).toInt().coerceAtLeast(0)"
    }

    /**
     * What the class has to declare for [values] in [scope]: the Manager that knows where the edges are, if any of them reads
     * one, and what sensing needs ([SensingCode.needsOf]).
     */
    fun needsOf(values: List<NumberValue>, scope: BlockScope) = (if (values.any { it.readsEdges }) setOf(BlockNeed.SCENES) else emptySet()) + SensingCode.needsOf(values, scope) +
        (if (values.any { it is NumberValue.TimeInState && CastCode.isMember(it.actorType, scope) }) setOf(BlockNeed.CAST) else emptySet())

    private fun edgeOf(edge: SceneEdge) = "$SCENES.edge(${ScenesCodeGenerator.edgeConstantOf(edge)})"

    /**
     * The whole numbers from [from] to [to], both included, or the one nearest to them if there is none between them. It
     * ends below `Int.MAX_VALUE`, since the random draw takes the number after its last.
     */
    private fun wholeRange(from: Float, to: Float): IntRange {
        val first = ceil(from).toInt().coerceAtMost(Int.MAX_VALUE - 1)
        val last = floor(to).toInt().coerceAtMost(Int.MAX_VALUE - 1)
        return if (last >= first) first..last else from.roundToInt().let { it..it }
    }

    private fun wholeRandom(range: IntRange) = "$RANDOM.nextInt(${range.first}, ${range.last + 1})"

    private fun propertyOf(value: NumberValue.Property, scope: BlockScope) =
        value.propertyReference?.takeIf { scope.hasProperty(it) }?.let { BlockCodeGenerator.propertyExpression(it, scope) }
}
