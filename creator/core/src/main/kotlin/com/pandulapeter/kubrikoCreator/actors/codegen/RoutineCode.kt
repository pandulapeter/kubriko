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
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.INDENT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.takesTime
import com.pandulapeter.kubrikoCreator.actors.values
import com.pandulapeter.kubrikoCreator.actors.waitsIn

/**
 * A routine's Blocks as a step counter its function advances ([EventType.isRoutine]): each Block that takes time
 * ([TimeBlock]) ends a step, and the sections holding one become steps of their own, jumping to each other, while every
 * other run of Blocks is generated as an Event's are. The function runs steps until one has to wait, so the Blocks
 * after a wait that is over run on the frame it ends, and each step it reaches on a frame allocates nothing.
 *
 * The routine is started by setting its step field to 0 and stopped by setting it to [ENDED], each counting its run
 * field up, so a run that something stopped or started again while its Blocks ran returns at its next step instead of
 * going on. A Repeat forever goes round at most once a frame, so it never keeps a frame from ending.
 *
 * A state's routine keeps its step in [STEP_FIELD] and its run in [RUN_FIELD], which every state's shares, since an
 * Actor is in one state at a time; a named routine ([EventType.ROUTINE]) and a custom Block that takes time keep their
 * own ([RoutineNaming.stepFieldOf], [CustomBlockRoutineCode.stepFieldOf]). A call of a custom Block that takes time
 * ends a step as a Wait does, the next running the custom Block until it ends, and so does a call of a hand-written
 * function that takes time, the next, from the following frame on, calling its step until that says it is done
 * ([CustomBlockCallCode.stepConditionOf]).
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

    private val stepField = if (eventType == EventType.STATE_ROUTINE) STEP_FIELD else prefix + RoutineNaming.STEP_SUFFIX
    private val runField = runFieldOf(eventType, prefix)
    private val nodes: List<Node> = parse()
    private val steps = mutableListOf<MutableList<String>>()
    private var current = newStep().let { steps[it] }
    private var code = BlockCode.NONE
    private val repeatFields = mutableListOf<String>()
    private val movingFields = mutableListOf<String>()
    private val rounds = mutableListOf<String>()
    private val waits: Boolean = blocks.any { it is TimeBlock.Wait }
    private var hasWaitStep = false
    private val awaitedField = "${prefix}Awaited"
    private var awaitsCustomBlock = false

    /**
     * The fields the function keeps between frames: how long the wait has left, how often the custom Block it waits for had
     * ended as it called it, how many rounds each Repeat section
     * that takes time has left, and where each moving Block goes.
     */
    val fields: List<String> by lazy {
        lines
        listOfNotNull("private var ${prefix}Wait = 0".takeIf { waits }, "private var $awaitedField = 0".takeIf { awaitsCustomBlock }) + repeatFields.map { "private var $it = 0" } + movingFields
    }

    /**
     * The function's body, with what its Blocks need of the class.
     */
    val lines: BlockCode by lazy {
        emit(nodes)
        jump(ENDED.toString(), yields = true)
        code.copy(
            lines = listOf("val $RUN_LOCAL = $runField") + listOfNotNull("var $OVERSHOOT_LOCAL = 0".takeIf { hasWaitStep }) + rounds.map { "var $it = false" } +
                "while (true) {" + "${INDENT}when ($stepField) {" +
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
        current += "if ($RUN_LOCAL != $runField${if (scope.kind == BlockTypeKind.ACTOR) " || $REMOVED_FIELD" else ""}) return"
        current += "$stepField = $step"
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
            is Node.Plain -> when (val block = blocks[node.index]) {
                is BlockDefinition.CallBlock -> {
                    val call = BlockCodeGenerator.blockCode(block, eventType, scope)
                    code += call.copy(lines = emptyList())
                    current += call.lines
                    val waitingLines = if (block.block in scope.timeWords) {
                        CustomBlockCallCode.stepConditionOf(block, scope, DELTA_TIME)?.let { listOf("if ($it) return") } ?: return
                    } else {
                        awaitsCustomBlock = true
                        current += "$awaitedField = ${CustomBlockRoutineCode.endsFieldOf(block.block)}"
                        CustomBlockRoutineCode.waitingLinesOf(block.block, awaitedField, DELTA_TIME)
                    }
                    val waiting = newStep()
                    // A function's step, as a Wait, counts only the frames after the call, so a timer it keeps is never cut short.
                    jump(waiting.toString(), yields = block.block in scope.timeWords)
                    start(waiting)
                    current += waitingLines
                    // A step of its own after it checks the run, which the custom Block's Blocks, or the function's step, may have stopped.
                    val after = newStep()
                    jump(after.toString())
                    start(after)
                }
                is TimeBlock.Wait -> {
                    code += BlockCode(emptyList(), needs = NumberValueCode.needsOf(block.values.numbers, scope))
                    hasWaitStep = true
                    current += "${prefix}Wait = ${NumberValueCode.millisecondsLess(block.seconds, OVERSHOOT_LOCAL, scope)}"
                    current += "$OVERSHOOT_LOCAL = 0"
                    val waiting = newStep()
                    jump(waiting.toString(), yields = true)
                    start(waiting)
                    current += "${prefix}Wait -= $DELTA_TIME"
                    current += "if (${prefix}Wait > 0) return"
                    current += "$OVERSHOOT_LOCAL = -${prefix}Wait"
                }
                is TimeBlock.WaitUntil -> {
                    val condition = ConditionCode.of(block.condition, scope)
                    code += condition.copy(lines = emptyList())
                    val waiting = newStep()
                    jump(waiting.toString())
                    start(waiting)
                    current += "if (!(${condition.lines.single()})) return"
                }
                is MovingBlock -> {
                    MovingCode.nowhereCommentOf(block, scope)?.let {
                        current += it
                        return
                    }
                    movingFields += MovingCode.fieldsOf(block, prefix, node.index, scope)
                    val start = MovingCode.startOf(block, prefix, node.index, scope)
                    val waiting = MovingCode.waitingOf(block, prefix, node.index, scope, DELTA_TIME)
                    code += start.copy(lines = emptyList()) + waiting.copy(lines = emptyList())
                    current += start.lines
                    val moving = newStep()
                    jump(moving.toString())
                    start(moving)
                    current += waiting.lines
                    // One that never ends returns on every frame, so the Blocks after it go into a step nothing reaches.
                    if (!MovingCode.endsOf(block)) start(newStep())
                }
                TimeBlock.RepeatForever -> Unit
                else -> error("${block::class.simpleName} doesn't take time.")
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
                code += BlockCode(emptyList(), needs = NumberValueCode.needsOf(opening.values.numbers, scope))
                current += "$counter = ${NumberValueCode.whole(opening.times, scope)}"
                val round = newStep()
                val after = newStep()
                jump(round.toString())
                start(round)
                current += "if ($counter <= 0) {"
                current += "$INDENT$stepField = $after"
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
     * Whether [node] takes time: a Block that does (one moving the Actor only in an Actor type, the comment it is
     * elsewhere taking none), a call of the type's own custom Block that does (another type's is a
     * comment), a Repeat forever, or an if or repeat section holding one, never a With Actors section, which goes through
     * its Actors in one frame, so one that takes time there is a comment.
     */
    private fun takesTime(node: Node): Boolean = when (node) {
        is Node.Plain -> blocks[node.index].let { it.waitsIn(scope.kind) || (it is BlockDefinition.CallBlock && it.takesTime(scope) && scope.isOwn(it.manager)) }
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
         * The field counting the runs of the routine of [eventType] whose function [prefix] names.
         */
        fun runFieldOf(eventType: EventType, prefix: String) = if (eventType == EventType.STATE_ROUTINE) RUN_FIELD else prefix + RoutineNaming.RUN_SUFFIX

        /**
         * What starts the routine of the state the Actor switched to from its first Block.
         */
        val RESTART_LINES = listOf("$STEP_FIELD = 0", "$RUN_FIELD++")

        /**
         * Declares the fields of [routines] ([RoutineNaming.stepFieldOf]), none of which runs yet.
         */
        fun StringBuilder.appendFields(routines: List<String>, visibility: String) = routines.forEach { routine ->
            appendLine()
            appendLine("    /**")
            appendLine("     * Where $routine has got to, $ENDED while it doesn't run, and how many times it was started or stopped.")
            appendLine("     */")
            appendLine("    $visibility var ${RoutineNaming.stepFieldOf(routine)} = $ENDED")
            appendLine("    $visibility var ${RoutineNaming.runFieldOf(routine)} = 0")
        }

        /**
         * The lines of the update noting the run of each of [routines] before any routine runs (the state's too), which
         * [appendCalls] then checks, so one that a routine starts, stops, or starts again begins on the next frame,
         * whatever their names' order.
         */
        fun StringBuilder.appendNotes(routines: List<String>) {
            routines.forEach { routine -> appendLine("        val ${runBeforeOf(routine)} = ${RoutineNaming.runFieldOf(routine)}") }
        }

        /**
         * The lines of the update running each of [routines] that runs, through its function's call, unless an earlier
         * one removed the Actor (where there is one: [isActor]), and its run is still the one [appendNotes] noted.
         */
        fun StringBuilder.appendCalls(routines: List<Pair<String, String>>, isActor: Boolean) {
            routines.forEach { (routine, call) ->
                val isRunning = "${RoutineNaming.stepFieldOf(routine)} != $ENDED && ${RoutineNaming.runFieldOf(routine)} == ${runBeforeOf(routine)}"
                appendLine("        if ($isRunning${if (isActor) " && !$REMOVED_FIELD" else ""}) $call")
            }
        }

        /**
         * [appendNotes] then [appendCalls], where no other routine runs in between (a Manager type's update).
         */
        fun StringBuilder.appendNotesAndCalls(routines: List<Pair<String, String>>) {
            appendNotes(routines.map { it.first })
            appendCalls(routines, isActor = false)
        }

        private fun runBeforeOf(routine: String) = "${RoutineNaming.runFieldOf(routine)}Before"

        /**
         * The code of [block], which starts or stops one of the type's routines, or a comment while it names none of
         * [BlockScope.routineNames].
         */
        fun codeOf(block: RoutineBlock, scope: BlockScope): BlockCode {
            val step = RoutineNaming.stepFieldOf(block.routine)
            val run = RoutineNaming.runFieldOf(block.routine)
            return BlockCode(
                when {
                    block.routine !in scope.routineNames -> listOf("// Choose one of the routines of ${scope.typeName} for this Block.")
                    block is RoutineBlock.StopRoutine -> listOf("$step = $ENDED", "$run++")
                    block is RoutineBlock.StartRoutine && block.restarts -> listOf("$step = 0", "$run++")
                    else -> listOf("if ($step == $ENDED) {", "$INDENT$step = 0", "$INDENT$run++", "}")
                },
            )
        }
        private const val RUN_LOCAL = "_run"
        private const val ROUND_LOCAL = "_hasGoneRound"

        /**
         * How far past its end the last Wait that ended on this frame went, which the next Wait started on the same frame
         * takes off its time, as a repeating Timer carries its overshoot; a Wait reached on a later frame starts whole.
         */
        private const val OVERSHOOT_LOCAL = "_waitOvershoot"
        private const val DELTA_TIME = "deltaTimeInMilliseconds"
    }
}
