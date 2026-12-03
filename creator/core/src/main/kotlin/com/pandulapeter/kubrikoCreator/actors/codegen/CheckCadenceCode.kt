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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.checkCadenceOf
import com.pandulapeter.kubrikoCreator.actors.scopesOf
import kotlin.math.roundToLong

/**
 * The if Blocks that check their condition only every so often ([checkCadenceOf]), each keeping its answer in fields of the class
 * next to the function it runs in. The first check is made at once, and the next one after a random part of the time, so the
 * Actors of a Scene don't all check on the same frame.
 */
internal object CheckCadenceCode {

    /**
     * The numbers of such Blocks of [events], which run in one function, by their index in each.
     */
    fun numbersIn(events: List<EventDefinition>, scope: BlockScope): List<Map<Int, Int>> {
        var next = 1
        return events.map { event ->
            val scopes = scope.forEvent(event).scopesOf(event.blocks)
            event.blocks.indices.filter { index ->
                val cadence = (event.blocks[index] as? BlockDefinition.If)?.let(scopes[index]::checkCadenceOf)
                cadence != null && cadence != NumberValue.Fixed(0f)
            }.associateWith { next++ }
        }
    }

    fun StringBuilder.appendCheckFields(numbers: Collection<Int>) = numbers.forEach { number ->
        appendLine()
        appendLine("    /**")
        appendLine("     * What an if Block found when it last checked its condition, and until it checks it again.")
        appendLine("     */")
        appendLine("    private var ${answer(number)} = false")
        appendLine("    private var ${remaining(number)} = Int.MIN_VALUE")
    }

    fun StringBuilder.appendCheckCountdowns(numbers: Collection<Int>) = numbers.forEach { number ->
        appendLine("        if (${remaining(number)} > 0) ${remaining(number)} -= deltaTimeInMilliseconds")
    }

    fun linesOf(block: BlockDefinition.If, number: Int, scope: BlockScope): List<String> {
        val cadence = checkNotNull(scope.checkCadenceOf(block))
        val milliseconds = if (cadence is NumberValue.Fixed) "${(cadence.value * 1000).roundToLong().coerceAtLeast(1)}f" else "${NumberValueCode.float(cadence, scope)} * 1000f"
        return listOf(
            "if (${remaining(number)} <= 0) {",
            "    ${remaining(number)} = ($milliseconds * (if (${remaining(number)} == Int.MIN_VALUE) ${ManagerTypeCodeGenerator.WIRING_NAME}.${ManagerTypeCodeGenerator.RANDOM_FIELD}.nextFloat() else 1f)).toInt()",
            "    ${answer(number)} = ${ConditionCode.of(block.condition, scope).lines.single()}",
            "}",
            "if (${answer(number)}) {",
        )
    }

    private fun answer(number: Int) = "_check${number}Answer"

    private fun remaining(number: Int) = "_check${number}RemainingInMilliseconds"
}
