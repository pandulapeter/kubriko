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
import com.pandulapeter.kubrikoCreator.actors.watchesForChange
import kotlin.math.roundToLong

/**
 * The if Blocks that check their condition only every so often ([checkCadenceOf]), or run only as it becomes true
 * ([watchesForChange]), each keeping its answer in fields of the class next to the function it runs in. A Manager type
 * outlives its Scenes, so it checks on every frame while a Scene is new, rather than acting on what it found in the
 * last one, and what it watches becomes true only in a settled Scene ([SceneLoadingCode.SCENE_SETTLED_FIELD]), never while
 * the Actors of one are taking the place of another's.
 */
internal object CheckCadenceCode {
    private const val CLOCK = "_checkClock"
    private const val NEXT_CHECK = "_nextCheck"
    private const val CHECKED_SCENE = "_checkedScene"
    private const val SCENE_SETTLES = "_sceneSettles"

    /**
     * Above an if Block set to run as its condition becomes true where nothing is watched, which only a file edited by hand
     * has, since its answer from the last frame would serve several Actors or rounds.
     */
    const val UNWATCHED_COMMENT = "// Only as it becomes true works only every frame, outside repeat and With Actors sections, so this if Block checks each time."

    /**
     * How long a Scene is new for a Manager type, which is longer than Kubriko takes to add its Actors.
     */
    private const val NEW_SCENE_IN_MILLISECONDS = 500
    private const val IS_SETTLED = "${BlockCodeGenerator.SCENES_FIELD}.${SceneLoadingCode.SCENE_SETTLED_FIELD}"
    private const val SCENE_CHANGES = "${BlockCodeGenerator.SCENES_FIELD}.${ScenesCodeGenerator.SCENE_CHANGES_FIELD}"

    fun needsOf(block: BlockDefinition.If, scope: BlockScope): Set<BlockNeed> = when {
        !isTimed(block, scope) -> if (isWatchedAcrossScenes(block, scope)) setOf(BlockNeed.SCENES) else emptySet()
        scope.kind == BlockTypeKind.MANAGER -> setOf(BlockNeed.CHECK_CLOCK, BlockNeed.SCENES)
        else -> setOf(BlockNeed.CHECK_CLOCK)
    }

    /**
     * Whether [block] is watched for becoming true by a Manager type, which outlives its Scenes, so a new Scene watches it
     * from the start, as if it had never run.
     */
    private fun isWatchedAcrossScenes(block: BlockDefinition.If, scope: BlockScope) = scope.kind == BlockTypeKind.MANAGER && scope.watchesForChange(block)

    private fun isTimed(block: BlockDefinition.If, scope: BlockScope) = scope.checkCadenceOf(block).let { it != null && it != NumberValue.Fixed(0f) }

    private fun keepsAnswer(block: BlockDefinition.If, scope: BlockScope) = isTimed(block, scope) || scope.watchesForChange(block)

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

    /**
     * The numbers of those of them, numbered as by [numbersIn], that check only every so often, rather than keeping their
     * answer to tell when it becomes true.
     */
    fun timedIn(events: List<EventDefinition>, scope: BlockScope, numbers: List<Map<Int, Int>>): Set<Int> = numbersWhere(events, scope, numbers, ::isTimed)

    /**
     * The numbers of those of them, numbered as by [numbersIn], that a Manager type watches across Scenes.
     */
    fun watchedAcrossScenesIn(events: List<EventDefinition>, scope: BlockScope, numbers: List<Map<Int, Int>>): Set<Int> =
        numbersWhere(events, scope, numbers, ::isWatchedAcrossScenes)

    private fun numbersWhere(events: List<EventDefinition>, scope: BlockScope, numbers: List<Map<Int, Int>>, isOne: (BlockDefinition.If, BlockScope) -> Boolean) =
        events.flatMapIndexed { eventIndex, event ->
            val scopes = scope.forEvent(event).scopesOf(event.blocks)
            numbers[eventIndex].filterKeys { index -> isOne(event.blocks[index] as BlockDefinition.If, scopes[index]) }.values
        }.toSet()

    fun StringBuilder.appendAnswerFields(numbers: Collection<Int>, timed: Set<Int>, acrossScenes: Set<Int>) = numbers.forEach { number ->
        appendLine()
        appendLine("    /**")
        appendLine("     * What an if Block found when it last checked its condition" + if (number in timed) ", and when it checks it again." else ".")
        if (number in acrossScenes) appendLine("     * In a new Scene it counts as never having checked.")
        appendLine("     */")
        appendLine("    private var ${answer(number)} = false")
        if (number in timed) appendLine("    private var ${time(number)} = Long.MIN_VALUE")
        if (number in acrossScenes) appendLine("    private var ${scene(number)} = -1")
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
            appendLine("        if ($CHECKED_SCENE != $SCENE_CHANGES || !$IS_SETTLED) {")
            appendLine("            $CHECKED_SCENE = $SCENE_CHANGES")
            appendLine("            $SCENE_SETTLES = $CLOCK + $NEW_SCENE_IN_MILLISECONDS")
            appendLine("        }")
        }
    }

    /**
     * The lines opening [block]'s section: checking its condition, at its cadence where it has one, and keeping the answer,
     * and running the Blocks on its answer, or only as it becomes true ([watchesForChange]).
     */
    fun linesOf(block: BlockDefinition.If, number: Int, scope: BlockScope): List<String> {
        val condition = ConditionCode.of(block.condition, scope).lines.single().let { if (isWatchedAcrossScenes(block, scope)) "$IS_SETTLED && ($it)" else it }
        val watches = scope.watchesForChange(block)
        val checking = if (isTimed(block, scope)) {
            val cadence = checkNotNull(scope.checkCadenceOf(block))
            val milliseconds = if (cadence is NumberValue.Fixed) "${(cadence.value * 1000).roundToLong().coerceAtLeast(1)}f" else "${NumberValueCode.float(cadence, scope)} * 1000f"
            val isNewScene = if (scope.kind == BlockTypeKind.MANAGER) " || $CLOCK < $SCENE_SETTLES" else ""
            listOf(
                "if ($CLOCK >= ${time(number)}$isNewScene) {",
                "    ${time(number)} = $NEXT_CHECK(${time(number)}, $milliseconds)",
                "    ${answer(number)} = $condition",
                "}",
            )
        } else {
            listOf("${answer(number)} = $condition")
        }
        val remembering = when {
            isWatchedAcrossScenes(block, scope) -> listOf("val ${was(number)} = ${answer(number)} && ${scene(number)} == $SCENE_CHANGES", "${scene(number)} = $SCENE_CHANGES")
            watches -> listOf("val ${was(number)} = ${answer(number)}")
            else -> emptyList()
        }
        return remembering + checking +
            if (watches) "if (${answer(number)} && !${was(number)}) {" else "if (${answer(number)}) {"
    }

    private fun answer(number: Int) = "_check${number}Answer"

    private fun was(number: Int) = "_check${number}Was"

    private fun scene(number: Int) = "_check${number}Scene"

    private fun time(number: Int) = "_check${number}Time"
}
