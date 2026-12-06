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
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.INDENT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.values
import kotlin.math.roundToInt

/**
 * A routine's Blocks as a step counter its function advances ([EventType.isRoutine]): each Block that takes time
 * ([TimeBlock]) ends a step, and the sections holding one become steps of their own, jumping to each other, while every
 * other run of Blocks is generated as an Event's are. The function runs steps until one has to wait, so the Blocks after
 * a wait that is over run on the frame it ends, and each step it reaches on a frame allocates nothing.
 *
 * The routine is started by setting [STEP_FIELD] to 0 and stopped by setting it to [ENDED], each counting [RUN_FIELD] up,
 * so a run that something stopped or started again while its Blocks ran returns at its next step instead of going on.
 * A Repeat forever goes round at most once a frame, so it never keeps a frame from ending.
 *
 * @param prefix What the fields only this routine's function uses start with: its function's name after an underscore.
 */
internal class RoutineCode(
    private val blocks: List<BlockDefinition>,
    private val eventType: EventType,
    private val scope: BlockScope,
    private val prefix: String,
) {
    private sealed interface Node {
        val first: Int
        val last: Int

        data class Plain(val index: Int) : Node {
            override val first get() = index
            override val last get() = index
        }

        data class Section(val opening: Int, val body: List<Node>, val elseBody: List<Node>?, override val last: Int) : Node {
            override val first get() = opening
        }
    }

    private val nodes: List<Node> = parse()
    private val steps = mutableListOf<MutableList<String>>()
    private var current = newStep().let { steps[it] }
    private var code = BlockCode.NONE
    private val repeatFields = mutableListOf<String>()
    private val rounds = mutableListOf<String>()
    private val waits: Boolean = blocks.any { it is TimeBlock.Wait }

    /**
     * The fields the function keeps between frames: how long the wait has left, and how many rounds each Repeat section
     * that takes time has left.
     */
    val fields: List<String> by lazy {
        lines
        listOfNotNull("private var ${prefix}Wait = 0".takeIf { waits }) + repeatFields.map { "private var $it = 0" }
    }

    /**
     * The function's body, with what its Blocks need of the class.
     */
    val lines: BlockCode by lazy {
        emit(nodes)
        jump(ENDED.toString(), yields = true)
        code.copy(
            lines = listOf("val $RUN_LOCAL = $RUN_FIELD") + rounds.map { "var $it = false" } + "while (true) {" + "${INDENT}when ($STEP_FIELD) {" +
                steps.flatMapIndexed { number, step ->
                    listOf("$INDENT$INDENT$number -> {") + step.map { if (it.isEmpty()) it else INDENT.repeat(3) + it } + "$INDENT$INDENT}"
                } + "$INDENT${INDENT}else -> return" + "$INDENT}" + "}",
            needs = code.needs + BlockNeed.MOVEMENT,
        )
    }

    private fun newStep(): Int {
        steps += mutableListOf<String>()
        return steps.lastIndex
    }

    private fun start(step: Int) {
        current = steps[step]
    }

    /**
     * Goes on at [step] (a number, or an expression of one), on this frame unless it [yields], unless the routine was stopped
     * or started again, or the Actor removed, since this step began.
     */
    private fun jump(step: String, yields: Boolean = false) {
        current += "if ($RUN_LOCAL != $RUN_FIELD${if (scope.kind == BlockTypeKind.ACTOR) " || $REMOVED_FIELD" else ""}) return"
        current += "$STEP_FIELD = $step"
        current += if (yields) "return" else "continue"
    }

    private fun emit(nodes: List<Node>) {
        var plain = mutableListOf<Node>()
        nodes.forEach { node ->
            if (takesTime(node)) {
                emitPlain(plain)
                plain = mutableListOf()
                emitTimed(node)
            } else {
                plain += node
            }
        }
        emitPlain(plain)
    }

    /**
     * The Blocks of [nodes], which take no time, as an Event's are. A run with a Kotlin Block goes round a loop once, so a
     * `break` or `continue` of its own, outside a loop it writes, ends the run rather than reaching the steps' loop.
     */
    private fun emitPlain(nodes: List<Node>) {
        if (nodes.isEmpty()) return
        val run = blocks.subList(nodes.first().first, nodes.last().last + 1)
        val generated = BlockCodeGenerator.sectionsCode(run, eventType, scope)
        code += generated.copy(lines = emptyList())
        current += if (run.any { it is BlockDefinition.Kotlin }) listOf("do {") + generated.lines.map { if (it.isEmpty()) it else INDENT + it } + "} while (false)" else generated.lines
    }

    private fun emitTimed(node: Node) {
        when (node) {
            is Node.Plain -> when (val block = blocks[node.index] as TimeBlock) {
                is TimeBlock.Wait -> {
                    code += BlockCode(emptyList(), needs = NumberValueCode.needsOf(block.values.numbers))
                    current += "${prefix}Wait = ${millisecondsOf(block.seconds)}"
                    val waiting = newStep()
                    jump(waiting.toString(), yields = true)
                    start(waiting)
                    current += "${prefix}Wait -= $DELTA_TIME"
                    current += "if (${prefix}Wait > 0) return"
                }
                is TimeBlock.WaitUntil -> {
                    val condition = ConditionCode.of(block.condition, scope)
                    code += condition.copy(lines = emptyList())
                    val waiting = newStep()
                    jump(waiting.toString())
                    start(waiting)
                    current += "if (!(${condition.lines.single()})) return"
                }
                TimeBlock.RepeatForever -> Unit
            }
            is Node.Section -> emitSection(node)
        }
    }

    private fun emitSection(section: Node.Section) {
        when (val opening = blocks[section.opening]) {
            is BlockDefinition.If -> {
                val condition = ConditionCode.of(opening.condition, scope)
                code += condition.copy(lines = emptyList())
                val then = newStep()
                val otherwise = section.elseBody?.let { newStep() }
                val after = newStep()
                jump("if (${condition.lines.single()}) $then else ${otherwise ?: after}")
                start(then)
                emit(section.body)
                jump(after.toString())
                if (otherwise != null) {
                    start(otherwise)
                    emit(checkNotNull(section.elseBody))
                    jump(after.toString())
                }
                start(after)
            }
            is BlockDefinition.Repeat -> {
                val counter = "${prefix}Repeat${section.opening}"
                repeatFields += counter
                code += BlockCode(emptyList(), needs = NumberValueCode.needsOf(opening.values.numbers))
                current += "$counter = ${NumberValueCode.whole(opening.times, scope)}"
                val round = newStep()
                val after = newStep()
                jump(round.toString())
                start(round)
                current += "if ($counter <= 0) {"
                current += "$INDENT$STEP_FIELD = $after"
                current += "${INDENT}continue"
                current += "}"
                current += "$counter--"
                emit(section.body)
                jump(round.toString())
                start(after)
            }
            TimeBlock.RepeatForever -> {
                val went = "${ROUND_LOCAL}${section.opening}"
                rounds += went
                val round = newStep()
                jump(round.toString())
                start(round)
                current += "if ($went) return"
                current += "$went = true"
                emit(section.body)
                jump(round.toString())
                start(newStep())
            }
            else -> error("${opening::class.simpleName} doesn't take time.")
        }
    }

    /**
     * [seconds] in milliseconds: worked out here when they are fixed, and through `toInt` otherwise, which turns a Property
     * that became NaN into no time rather than throwing.
     */
    private fun millisecondsOf(seconds: NumberValue) = if (seconds is NumberValue.Fixed) {
        (if (seconds.value.isFinite()) (seconds.value * 1000).roundToInt() else 0).toString()
    } else {
        "(${NumberValueCode.float(seconds, scope)} * 1000f).toInt()"
    }

    /**
     * Whether [node] takes time: a Block that does, a Repeat forever, or an if or repeat section holding one, never a With
     * Actors section, which goes through its Actors in one frame, so one that takes time there is a comment.
     */
    private fun takesTime(node: Node): Boolean = when (node) {
        is Node.Plain -> blocks[node.index] is TimeBlock
        is Node.Section -> when (blocks[node.opening]) {
            TimeBlock.RepeatForever -> true
            is BlockDefinition.WithActors -> false
            else -> (node.body + node.elseBody.orEmpty()).any(::takesTime)
        }
    }

    private fun parse(): List<Node> {
        val (nesting, _) = BlockNesting.of(blocks)
        var index = 0
        fun parseLevel(): List<Node> = buildList {
            while (index < blocks.size) {
                when (nesting[index].role) {
                    BlockNesting.Role.CLOSES, BlockNesting.Role.ELSE -> return@buildList
                    BlockNesting.Role.OPENS -> {
                        val opening = index++
                        val body = parseLevel()
                        val elseBody = if (index < blocks.size && nesting[index].role == BlockNesting.Role.ELSE) {
                            index++
                            parseLevel()
                        } else {
                            null
                        }
                        val last = if (index < blocks.size && nesting[index].role == BlockNesting.Role.CLOSES) index++ else blocks.lastIndex
                        add(Node.Section(opening, body, elseBody, last))
                    }
                    BlockNesting.Role.PLAIN, BlockNesting.Role.STRAY -> add(Node.Plain(index++))
                }
            }
        }
        return parseLevel()
    }

    companion object {
        const val PREFIX = "_routine"
        const val STEP_FIELD = "_routineStep"
        const val RUN_FIELD = "_routineRun"
        const val ENDED = -1

        /**
         * What starts the routine of the state the Actor switched to from its first Block.
         */
        val RESTART_LINES = listOf("$STEP_FIELD = 0", "$RUN_FIELD++")
        private const val RUN_LOCAL = "_run"
        private const val ROUND_LOCAL = "_hasGoneRound"
        private const val DELTA_TIME = "deltaTimeInMilliseconds"
    }
}
