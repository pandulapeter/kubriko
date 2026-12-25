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
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.INDENT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.withValuesOf
import com.pandulapeter.kubrikoCreator.actors.takesTime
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
 * A conversation ([EventType.CONVERSATION]) is one too, sharing its step with the others: saying a line and asking a question
 * each end a step, and each of its sections starts one that Go to section jumps to ([ConversationBlockCode]).
 *
 * @param prefix What the fields only this routine's function uses start with: its function's name after an underscore.
 */
internal class RoutineCode(
    private val blocks: List<BlockDefinition>,
    private val eventType: EventType,
    private val scope: BlockScope,
    private val prefix: String,
) {
    private val stepField = if (eventType.sharesSteps) STEP_FIELD else prefix + RoutineNaming.STEP_SUFFIX
    private val runField = runFieldOf(eventType, prefix)
    private val nodes: List<RoutineNode> = RoutineNode.of(blocks)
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
    private val conversationField = "${prefix}Conversation"
    private var awaitsConversation = false
    private val eventField = "${prefix}Event"
    private var awaitsEvent = false

    /**
     * The step each section of a conversation starts at, by the index of its Block: the first of each name, outside other sections,
     * since nothing goes to any other.
     */
    private val sectionSteps: Map<Int, Int> = if (eventType == EventType.CONVERSATION) {
        nodes.filterIsInstance<RoutineNode.Plain>().map { it.index }.filter { !sectionNameAt(it).isNullOrEmpty() }.distinctBy(::sectionNameAt).associateWith { newStep() }
    } else {
        emptyMap()
    }

    /**
     * The fields the function keeps between frames: how long the wait has left, how often the custom Block it waits for had
     * ended as it called it, which conversation it waits for, how many rounds each Repeat section
     * that takes time has left, and where each moving Block goes.
     */
    val fields: List<String> by lazy {
        lines
        listOfNotNull("private var ${prefix}Wait = 0".takeIf { waits }, "private var $awaitedField = 0".takeIf { awaitsCustomBlock }, "private var $conversationField = 0".takeIf { awaitsConversation }, "private var $eventField = 0".takeIf { awaitsEvent }) + repeatFields.map { "private var $it = 0" } + movingFields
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

    private fun emit(nodes: List<RoutineNode>) {
        var plain = mutableListOf<RoutineNode>()
        val sequence = if (eventType == EventType.CONVERSATION) RoutineNode.withQuestions(nodes, blocks) else nodes
        sequence.forEachIndexed { index, node ->
            if (takesTime(node)) {
                emitPlain(plain)
                plain = mutableListOf()
                val isBeforeChoices = sequence.subList(index + 1, sequence.size).firstOrNull { !it.isNote(blocks) } is RoutineNode.Question
                emitTimed(node, isBeforeChoices)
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
    private fun emitPlain(nodes: List<RoutineNode>) {
        if (nodes.isEmpty()) return
        val run = blocks.subList(nodes.first().first, nodes.last().last + 1)
        val generated = BlockCodeGenerator.sectionsCode(run, eventType, scope)
        code += generated.copy(lines = emptyList())
        current += if (run.any { it is BlockDefinition.Kotlin }) listOf("do {") + generated.lines.map { if (it.isEmpty()) it else INDENT + it } + "} while (false)" else generated.lines
    }

    private fun emitTimed(node: RoutineNode, isBeforeChoices: Boolean) {
        when (node) {
            is RoutineNode.Plain -> when (val block = blocks[node.index]) {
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
                    code += BlockCode.NONE.withValuesOf(block, scope)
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
                    code += (start + waiting).copy(lines = emptyList()).withValuesOf(block, scope)
                    current += start.lines
                    val moving = newStep()
                    jump(moving.toString())
                    start(moving)
                    current += waiting.lines
                    // One that never ends returns on every frame, so the Blocks after it go into a step nothing reaches.
                    if (!MovingCode.endsOf(block)) start(newStep())
                }
                is TimeBlock.WaitForEvent -> emitWaitForEvent(block)
                is ConversationBlock -> emitConversationBlock(block, node.index, isBeforeChoices)
                is StoryBlock -> StorylineCode.followingOf(block, scope)?.let {
                    current += it
                    leaveTo(ENDED)
                } ?: run { current += StorylineCode.missingCommentOf(block as StoryBlock.GoToBeat) }
                TimeBlock.RepeatForever -> Unit
                else -> error("${block::class.simpleName} doesn't take time.")
            }
            is RoutineNode.Section -> emitSection(node)
            is RoutineNode.Question -> emitQuestion(node)
        }
    }

    private fun emitWaitForEvent(block: TimeBlock.WaitForEvent) {
        if (eventType == EventType.CONVERSATION) {
            current += "// A conversation receives no custom Event, so it can't wait for one."
            return
        }
        if (block.event !in scope.customEvents) {
            current += if (block.event.isEmpty()) "// Choose the custom Event this Block waits for." else "// There is no custom Event called ${block.event} to wait for."
            return
        }
        awaitsEvent = true
        current += "$eventField = ${WaitingForEventCode.fieldOf(block.event)}"
        goOnTo(newStep())
        current += "if (${WaitingForEventCode.fieldOf(block.event)} == $eventField) return"
    }

    private fun emitConversationBlock(block: ConversationBlock, index: Int, isBeforeChoices: Boolean) {
        when (block) {
            is ConversationBlock.Say -> {
                add(ConversationBlockCode.sayingOf(block, scope, isBeforeChoices))
                goOnTo(newStep())
                current += "if (!_isSaid()) return"
                goOnTo(newStep())
            }
            is ConversationBlock.Section -> goOnTo(sectionSteps.getValue(index))
            is ConversationBlock.GoToSection -> leaveTo(checkNotNull(stepOfSection(block.name)))
            ConversationBlock.EndConversation -> leaveTo(ENDED)
            is ConversationBlock.StartConversation -> if (eventType == EventType.CONVERSATION) {
                current += checkNotNull(ConversationBlockCode.followingOf(block, scope))
                leaveTo(ENDED)
            } else {
                val starting = checkNotNull(ConversationBlockCode.startingOf(block, scope))
                code += starting.copy(lines = emptyList())
                awaitsConversation = true
                goOnTo(newStep())
                current += "$conversationField = ${starting.lines.single()}"
                current += "if ($conversationField < 0) return"
                goOnTo(newStep())
                current += "if (!${ConversationsCode.receiverIn(scope)}isOver($conversationField)) return"
                goOnTo(newStep())
            }
            is ConversationBlock.Choice, ConversationBlock.AdvanceConversation, is ConversationBlock.HighlightChoice, is ConversationBlock.SayAloud -> error("${block::class.simpleName} is no step of its own.")
        }
    }

    private fun add(line: BlockCode) {
        code += line.copy(lines = emptyList())
        current += line.lines
    }

    private fun goOnTo(step: Int) {
        jump(step.toString())
        start(step)
    }

    /**
     * Goes on at [step] from the next frame on, so going round never keeps a frame from ending. The Blocks after it go into a step
     * nothing reaches.
     */
    private fun leaveTo(step: Int) {
        jump(step.toString(), yields = true)
        start(newStep())
    }

    /**
     * Offers the choices of [question], and goes on with the Blocks of the one chosen, then with those after them all.
     */
    private fun emitQuestion(question: RoutineNode.Question) {
        val choices = mutableListOf<RoutineNode.Section>()
        question.nodes.forEach { emitOffer(it, choices, depth = 0) }
        current += "_offer()"
        goOnTo(newStep())
        current += "val $CHOSEN_LOCAL = _chosen()"
        current += "if ($CHOSEN_LOCAL == -1) return"
        val bodies = choices.map { newStep() }
        val after = newStep()
        jump("when ($CHOSEN_LOCAL) { ${choices.zip(bodies).joinToString("") { (choice, step) -> "${choice.opening} -> $step; " }}else -> $after }")
        choices.zip(bodies).forEach { (choice, step) ->
            start(step)
            emit(choice.body)
            jump(after.toString())
        }
        start(after)
    }

    private fun emitOffer(node: RoutineNode, choices: MutableList<RoutineNode.Section>, depth: Int) {
        fun write(line: String) {
            current += INDENT.repeat(depth) + line
        }
        if (node !is RoutineNode.Section) return
        when (val opening = blocks[node.opening]) {
            is ConversationBlock.Choice -> {
                choices += node
                val offering = ConversationBlockCode.offeringOf(opening, node.opening, scope)
                code += offering.copy(lines = emptyList())
                write(offering.lines.single())
            }
            is BlockDefinition.If -> {
                val condition = ConditionCode.of(opening.condition, scope)
                code += condition.copy(lines = emptyList())
                write("if (${condition.lines.single()}) {")
                node.body.forEach { emitOffer(it, choices, depth + 1) }
                node.elseBody?.let { otherwise ->
                    write("} else {")
                    otherwise.forEach { emitOffer(it, choices, depth + 1) }
                }
                write("}")
            }
            else -> Unit
        }
    }

    private fun emitSection(section: RoutineNode.Section) {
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
                code += BlockCode.NONE.withValuesOf(opening, scope)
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
     * comment), a Repeat forever, a choice of a conversation, or an if or repeat section holding one, never a With Actors section, which goes through
     * its Actors in one frame, so one that takes time there is a comment. In a conversation so do the Blocks it is made of,
     * wherever they are not a comment, and in any routine starting a conversation.
     */
    private fun takesTime(node: RoutineNode): Boolean = when (node) {
        is RoutineNode.Question -> true
        is RoutineNode.Plain -> blocks[node.index].let { when (it) {
            is ConversationBlock -> isStep(it, node.index)
            is StoryBlock -> eventType == EventType.BEAT
            else -> it.waitsIn(scope.kind)
        } || (it is BlockDefinition.CallBlock && it.takesTime(scope) && scope.isOwn(it.manager)) }
        is RoutineNode.Section -> when (blocks[node.opening]) {
            TimeBlock.RepeatForever -> true
            is BlockDefinition.WithActors -> false
            is ConversationBlock.Choice -> eventType == EventType.CONVERSATION
            else -> (node.body + node.elseBody.orEmpty()).any(::takesTime)
        }
    }

    private fun isStep(block: ConversationBlock, index: Int): Boolean = when (block) {
        is ConversationBlock.StartConversation -> ConversationBlockCode.startingOf(block, scope) != null
        is ConversationBlock.Say, ConversationBlock.EndConversation -> eventType == EventType.CONVERSATION
        is ConversationBlock.Section -> index in sectionSteps
        is ConversationBlock.GoToSection -> stepOfSection(block.name) != null
        is ConversationBlock.Choice, ConversationBlock.AdvanceConversation, is ConversationBlock.HighlightChoice, is ConversationBlock.SayAloud -> false
    }

    private fun sectionNameAt(index: Int) = (blocks[index] as? ConversationBlock.Section)?.name

    private fun stepOfSection(name: String): Int? = sectionSteps.entries.firstOrNull { sectionNameAt(it.key) == name }?.value

    companion object {
        /**
         * Whether the routines of this type share where they have got to, only one of which runs at a time.
         */
        private val EventType.sharesSteps get() = this == EventType.STATE_ROUTINE || this == EventType.CONVERSATION || this == EventType.BEAT

        const val PREFIX = "_routine"
        const val STEP_FIELD = "_routineStep"
        const val RUN_FIELD = "_routineRun"
        const val ENDED = -1

        /**
         * The field counting the runs of the routine of [eventType] whose function [prefix] names.
         */
        fun runFieldOf(eventType: EventType, prefix: String) = if (eventType.sharesSteps) RUN_FIELD else prefix + RoutineNaming.RUN_SUFFIX

        /**
         * What starts the routine of the state the Actor switched to from its first Block.
         */
        val RESTART_LINES = listOf("$STEP_FIELD = 0", "$RUN_FIELD++")

        private const val RUN_LOCAL = "_run"
        private const val CHOSEN_LOCAL = "_choice"
        private const val ROUND_LOCAL = "_hasGoneRound"

        /**
         * How far past its end the last Wait that ended on this frame went, which the next Wait started on the same frame
         * takes off its time, as a repeating Timer carries its overshoot; a Wait reached on a later frame starts whole.
         */
        private const val OVERSHOOT_LOCAL = "_waitOvershoot"
        private const val DELTA_TIME = "deltaTimeInMilliseconds"
    }
}
