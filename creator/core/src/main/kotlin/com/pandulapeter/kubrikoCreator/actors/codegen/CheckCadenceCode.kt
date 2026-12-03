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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.checkCadenceOf
import com.pandulapeter.kubrikoCreator.actors.scopesOf
import kotlin.math.roundToLong

/**
 * The if Blocks that check their condition only every so often ([checkCadenceOf]), each keeping its answer in fields of the
 * class next to the function it runs in. A Manager type outlives its Scenes, so it checks on every frame while a Scene is new,
 * rather than acting on what it found in the last one.
 */
internal object CheckCadenceCode {
    private const val CLOCK = "_checkClock"
    private const val NEXT_CHECK = "_nextCheck"
    private const val CHECKED_SCENE = "_checkedScene"
    private const val SCENE_SETTLES = "_sceneSettles"

    /**
     * How long a Scene is new for a Manager type, which is longer than Kubriko takes to add its Actors.
     */
    private const val NEW_SCENE_IN_MILLISECONDS = 500
    private const val SCENE_CHANGES = "${BlockCodeGenerator.SCENES_FIELD}.${ScenesCodeGenerator.SCENE_CHANGES_FIELD}"

    fun needsOf(block: BlockDefinition.If, scope: BlockScope): Set<BlockNeed> = when {
        !keepsAnswer(block, scope) -> emptySet()
        scope.kind == BlockTypeKind.MANAGER -> setOf(BlockNeed.CHECK_CLOCK, BlockNeed.SCENES)
        else -> setOf(BlockNeed.CHECK_CLOCK)
    }

    private fun keepsAnswer(block: BlockDefinition.If, scope: BlockScope) = scope.checkCadenceOf(block).let { it != null && it != NumberValue.Fixed(0f) }

    /**
     * The numbers of such Blocks of [events], which run in one function, by their index in each.
     */
    fun numbersIn(events: List<EventDefinition>, scope: BlockScope): List<Map<Int, Int>> {
        var next = 1
        return events.map { event ->
            val scopes = scope.forEvent(event).scopesOf(event.blocks)
            event.blocks.indices.filter { index -> (event.blocks[index] as? BlockDefinition.If)?.let { keepsAnswer(it, scopes[index]) } == true }.associateWith { next++ }
        }
    }

    fun StringBuilder.appendAnswerFields(numbers: Collection<Int>) = numbers.forEach { number ->
        appendLine()
        appendLine("    /**")
        appendLine("     * What an if Block found when it last checked its condition, and when it checks it again.")
        appendLine("     */")
        appendLine("    private var ${answer(number)} = false")
        appendLine("    private var ${time(number)} = Long.MIN_VALUE")
    }

    /**
     * What tells every such Block of a class when to check again.
     *
     * @param visibility `private` for a type of its own or a Manager type, `protected` for a family's base class.
     */
    fun StringBuilder.appendClockMembers(visibility: String, kind: BlockTypeKind) {
        appendLine()
        appendLine("    $visibility var $CLOCK = 0L")
        if (kind == BlockTypeKind.MANAGER) {
            appendLine("    private var $CHECKED_SCENE = -1")
            appendLine("    private var $SCENE_SETTLES = 0L")
        }
        appendLine()
        appendLine("    /**")
        appendLine("     * When a condition due at [time] is checked again. The first time, and after a frame longer than the time between its")
        appendLine("     * checks, that is at random, so the Actors of a Scene don't all check on the same frame.")
        appendLine("     */")
        appendLine("    $visibility fun $NEXT_CHECK(time: Long, milliseconds: Float): Long {")
        appendLine("        val next = time + milliseconds.toLong()")
        appendLine("        return when {")
        // Checked early, as a new Scene's Manager types do.
        appendLine("            time > $CLOCK -> time")
        appendLine("            next > $CLOCK -> next")
        appendLine("            else -> $CLOCK + (milliseconds * ${NumberValueCode.RANDOM}.nextFloat()).toLong()")
        appendLine("        }")
        appendLine("    }")
    }

    /**
     * Moves the clock on, once in each frame.
     */
    fun StringBuilder.appendClockUpdate(kind: BlockTypeKind) {
        appendLine("        $CLOCK += deltaTimeInMilliseconds")
        if (kind == BlockTypeKind.MANAGER) {
            appendLine("        if ($CHECKED_SCENE != $SCENE_CHANGES) {")
            appendLine("            $CHECKED_SCENE = $SCENE_CHANGES")
            appendLine("            $SCENE_SETTLES = $CLOCK + $NEW_SCENE_IN_MILLISECONDS")
            appendLine("        }")
        }
    }

    fun linesOf(block: BlockDefinition.If, number: Int, scope: BlockScope): List<String> {
        val cadence = checkNotNull(scope.checkCadenceOf(block))
        val milliseconds = if (cadence is NumberValue.Fixed) "${(cadence.value * 1000).roundToLong().coerceAtLeast(1)}f" else "${NumberValueCode.float(cadence, scope)} * 1000f"
        val isNewScene = if (scope.kind == BlockTypeKind.MANAGER) " || $CLOCK < $SCENE_SETTLES" else ""
        return listOf(
            "if ($CLOCK >= ${time(number)}$isNewScene) {",
            "    ${time(number)} = $NEXT_CHECK(${time(number)}, $milliseconds)",
            "    ${answer(number)} = ${ConditionCode.of(block.condition, scope).lines.single()}",
            "}",
            "if (${answer(number)}) {",
        )
    }

    private fun answer(number: Int) = "_check${number}Answer"

    private fun time(number: Int) = "_check${number}Time"
}
