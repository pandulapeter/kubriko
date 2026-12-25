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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral

/**
 * What an Actor senses of the Actors around it ([NumberValue.Sensing]), measured between their positions by functions of
 * its class ([BlockNeed.SENSING]). The nearest Actor of a type is the registry's, as the distance condition's is, and the
 * Actors counted are their class's list ([ActorListsCode]), so none of it looks through the whole Scene or allocates.
 */
internal object SensingCode {
    private const val DISTANCE_FUNCTION = "_distanceTo"
    private const val DIRECTION_FUNCTION = "_directionTo"
    private const val COUNT_FUNCTION = "_countWithin"
    private const val NONE_DISTANCE = "Float.MAX_VALUE"

    /**
     * [value] as one operand: endlessly far, a direction of 0, or a count of 0 where there is nothing to sense, which is
     * so in a Manager type, for a type that doesn't exist or isn't chosen, and for the other Actor where there is none.
     */
    fun float(value: NumberValue.Sensing, scope: BlockScope): String {
        val none = when (value) {
            is NumberValue.DistanceTo -> NONE_DISTANCE
            is NumberValue.DirectionTo, is NumberValue.ActorsWithin -> "0f"
        }
        if (scope.kind != BlockTypeKind.ACTOR) return none
        val actorType = value.sensedType
        val target = when {
            actorType == null -> OtherActorCode.OTHER.takeIf { scope.otherActor != null }
            (value !is NumberValue.ActorsWithin && scope.actorTypeOf(actorType) != null) || actorType in scope.actorTypeNames -> ActorTypeValueCode.nearestCall(stringLiteral(actorType), "this")
            else -> null
        } ?: return none
        return when (value) {
            is NumberValue.DistanceTo -> if (actorType == null) "$DISTANCE_FUNCTION($target)" else ActorTypeValueCode.distanceCall(stringLiteral(actorType), "this")
            is NumberValue.DirectionTo -> "$DIRECTION_FUNCTION($target)"
            is NumberValue.ActorsWithin -> {
                val actorClass = scope.classOf(value.actorType)
                "$COUNT_FUNCTION(${ActorListsCode.of(actorClass)}, ${NumberValueCode.float(value.distance, scope)}) { _actor -> _actor.$REMOVED_FIELD }.toFloat()"
            }
        }
    }

    /**
     * [value] as a whole number of at least [minimum], which is what endlessly far is, so a repeat of the distance to an
     * Actor that isn't there runs no round rather than [Int.MAX_VALUE] in one frame.
     */
    fun whole(value: NumberValue.Sensing, scope: BlockScope, minimum: Int): String {
        val float = float(value, scope)
        return when {
            float == NONE_DISTANCE -> minimum.toString()
            value is NumberValue.DistanceTo -> "$float.let { if (it == $NONE_DISTANCE) $minimum else it.toInt().coerceAtLeast($minimum) }"
            else -> "$float.toInt().coerceAtLeast($minimum)"
        }
    }

    /**
     * What the class has to declare for [values]: its functions, and the lookups of the nearest Actor and of the Actors of
     * a type, only in an Actor type, which alone senses.
     */
    fun needsOf(values: List<NumberValue>, scope: BlockScope): Set<BlockNeed> {
        if (scope.kind != BlockTypeKind.ACTOR) return emptySet()
        val sensing = values.filterIsInstance<NumberValue.Sensing>()
        return buildSet {
            sensing.forEach { value ->
                val actorType = value.sensedType
                when {
                    actorType == null -> if (scope.otherActor != null) add(BlockNeed.SENSING)
                    scope.actorTypeOf(actorType) == null || (value is NumberValue.ActorsWithin && actorType !in scope.actorTypeNames) -> Unit
                    value is NumberValue.ActorsWithin -> addAll(listOf(BlockNeed.SENSING, BlockNeed.ACTOR_LISTS))
                    value is NumberValue.DistanceTo -> addAll(ActorTypeValueCode.needs)
                    else -> addAll(ActorTypeValueCode.needs + BlockNeed.SENSING)
                }
            }
        }
    }

    /**
     * The class's functions measuring from its Actor, with [visibility]: `private` for a type of its own, `protected` for
     * a family's base class. A direction is clockwise from the right, as Move in a direction takes it (a radian is
     * 57.29578 degrees).
     */
    fun StringBuilder.appendFunctions(visibility: String) {
        appendLine()
        appendLine("    /**")
        appendLine("     * The distance from this Actor's position to [other]'s, or Float.MAX_VALUE if it has none.")
        appendLine("     */")
        appendLine("    $visibility fun $DISTANCE_FUNCTION(other: Any?): Float {")
        appendLine("        if (other !is ${ActorTypeValueCode.POSITIONABLE}) return $NONE_DISTANCE")
        appendLine("        val offset = other.body.position - body.position")
        appendLine("        return kotlin.math.sqrt(offset.x.raw * offset.x.raw + offset.y.raw * offset.y.raw)")
        appendLine("    }")
        appendLine()
        appendLine("    /**")
        appendLine("     * The direction from this Actor's position towards [other]'s, in degrees from 0 up to 360, clockwise from the right,")
        appendLine("     * or 0 if it has none or is right here.")
        appendLine("     */")
        appendLine("    $visibility fun $DIRECTION_FUNCTION(other: Any?): Float {")
        appendLine("        if (other !is ${ActorTypeValueCode.POSITIONABLE}) return 0f")
        appendLine("        val offset = other.body.position - body.position")
        appendLine("        if (offset.x.raw == 0f && offset.y.raw == 0f) return 0f")
        appendLine("        val degrees = kotlin.math.atan2(offset.y.raw, offset.x.raw) * 57.29578f")
        appendLine("        return if (degrees < 0f) degrees + 360f else degrees")
        appendLine("    }")
        appendLine()
        appendLine("    /**")
        appendLine("     * How many of [actors] other than this one, that [isRemoved] doesn't tell apart, are within [distance] of it.")
        appendLine("     */")
        appendLine("    $visibility inline fun <T : ${ActorTypeValueCode.POSITIONABLE}> $COUNT_FUNCTION(actors: List<T>, distance: Float, isRemoved: (T) -> Boolean): Int {")
        appendLine("        if (distance < 0f) return 0")
        appendLine("        val limit = distance * distance")
        appendLine("        var count = 0")
        appendLine("        for (index in actors.indices) {")
        appendLine("            val actor = actors[index]")
        appendLine("            if (actor === this || isRemoved(actor)) continue")
        appendLine("            val offset = actor.body.position - body.position")
        appendLine("            if (offset.x.raw * offset.x.raw + offset.y.raw * offset.y.raw <= limit) count++")
        appendLine("        }")
        appendLine("        return count")
        appendLine("    }")
    }
}
