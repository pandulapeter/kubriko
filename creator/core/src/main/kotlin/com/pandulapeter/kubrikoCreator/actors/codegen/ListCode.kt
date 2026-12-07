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
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.ListChange
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyReference
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.propertyReference

/**
 * The code of list Properties, which are ordinary read-only lists that a Block replaces with a changed copy: reading one
 * allocates nothing, and a Manager type's texts follow it as they follow its other Properties.
 */
internal object ListCode {
    private const val REGISTRY = ActorTypeCodeGenerator.REGISTRY_NAME
    private const val HOLDS_FUNCTION = "holds"
    private const val WITHOUT_FUNCTION = "without"

    /**
     * A list of [items], each already a literal of [type].
     */
    fun literal(items: List<String>, type: String) = if (items.isEmpty()) "emptyList<$type>()" else items.joinToString(prefix = "listOf(", postfix = ")")

    /**
     * What [block] makes of the list [property] is the expression of.
     */
    fun changed(block: ListBlock, property: String, scope: BlockScope) = when (block.change) {
        ListChange.ADD -> when (block) {
            is ListBlock.ChangeNumberList -> "$property + ${NumberValueCode.float(block.value, scope)}"
            is ListBlock.ChangeTextList -> "$property + ${TextAndToggleValueCode.text(block.value, scope)}"
        }
        ListChange.REMOVE -> when (block) {
            is ListBlock.ChangeNumberList -> "$REGISTRY.$WITHOUT_FUNCTION($property, ${NumberValueCode.float(block.value, scope)})"
            is ListBlock.ChangeTextList -> "$property - ${TextAndToggleValueCode.text(block.value, scope)}"
        }
        ListChange.REMOVE_FIRST -> "$property.drop(1)"
        ListChange.REMOVE_LAST -> "$property.dropLast(1)"
        // Rather than an empty list, whose function may be called like one of the type's own custom Blocks.
        ListChange.CLEAR -> "$property.take(0)"
    }

    /**
     * Whether the number list [property] is the expression of holds [value].
     */
    fun holds(property: String, value: NumberValue, scope: BlockScope) = "$REGISTRY.$HOLDS_FUNCTION($property, ${NumberValueCode.float(value, scope)})"

    fun item(value: NumberValue.Item, scope: BlockScope) = itemOf(value.propertyReference, value.position, "0f", scope)

    fun item(value: TextValue.Item, scope: BlockScope) = itemOf(value.propertyReference, value.position, "\"\"", scope)

    /**
     * How many items the list has, as an `Int`, or null if there is no such list.
     */
    fun count(value: NumberValue.Count, scope: BlockScope) = expressionOf(value.propertyReference, scope)?.let { "$it.size" }

    private fun itemOf(reference: PropertyReference?, position: NumberValue, default: String, scope: BlockScope) =
        expressionOf(reference, scope)?.let { "($it.getOrNull(${indexOf(position, scope)}) ?: $default)" } ?: default

    private fun expressionOf(reference: PropertyReference?, scope: BlockScope) =
        reference?.takeIf { scope.hasProperty(it) }?.let { BlockCodeGenerator.propertyExpression(it, scope) }

    /**
     * Unlike [NumberValueCode.whole], a position before the first item stays one, where the list has none.
     */
    private fun indexOf(position: NumberValue, scope: BlockScope) = when (position) {
        is NumberValue.Fixed, is NumberValue.Random -> NumberValueCode.whole(position, scope, minimum = -1)
        is NumberValue.Count -> count(position, scope) ?: "0"
        is NumberValue.Property, is NumberValue.Item, is NumberValue.Edge, is NumberValue.BetweenEdges, is NumberValue.Result, is NumberValue.TimeInState, is NumberValue.Sensing ->
            "${NumberValueCode.float(position, scope)}.toInt()"
    }

    /**
     * The registry's functions looking for a number in a list, which compare the numbers themselves: the list's own would
     * allocate one for each look, and tell 0 from -0.
     */
    fun StringBuilder.appendFunctions() {
        appendLine()
        appendLine("    /**")
        appendLine("     * Whether [numbers] holds [value].")
        appendLine("     */")
        appendLine("    fun $HOLDS_FUNCTION(numbers: List<Float>, value: Float): Boolean {")
        appendLine("        for (index in numbers.indices) if (numbers[index] == value) return true")
        appendLine("        return false")
        appendLine("    }")
        appendLine()
        appendLine("    /**")
        appendLine("     * [numbers] without the first one that is [value], if there is one.")
        appendLine("     */")
        appendLine("    fun $WITHOUT_FUNCTION(numbers: List<Float>, value: Float): List<Float> {")
        appendLine("        val removed = numbers.indexOfFirst { it == value }")
        appendLine("        return if (removed < 0) numbers else numbers.filterIndexed { index, _ -> index != removed }")
        appendLine("    }")
    }
}
