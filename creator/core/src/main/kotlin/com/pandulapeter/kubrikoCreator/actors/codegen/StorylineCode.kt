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

import com.pandulapeter.kubrikoCreator.actors.BeatCheck
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.actors.Storylines

/**
 * The beats of a Manager type ([EventType.BEAT]): each is a function advancing its steps as a routine's does ([RoutineCode]), only
 * the one the story is at, so they share where it has got to, as an Actor's states share their routines'. Where the story is is
 * kept by `codegen/GeneratedStoryline.kt` among the resources, which Creator's own tests compile and run.
 */
internal object StorylineCode {
    const val FIELD = "storyline"

    /**
     * The function of the beat called [name].
     */
    fun functionOf(name: String) = "_beat$name"

    /**
     * The members of a class with the beats of [definition], each journal text read in [scope]; the numbers of its beats are named, so
     * that other classes read them.
     */
    fun StringBuilder.appendMembers(definition: ManagerTypeDefinition, scope: BlockScope) {
        val names = Storylines.beatNamesOf(definition)
        if (names.isEmpty()) return
        appendLine()
        appendLine("    /**")
        appendLine("     * Where the story is.")
        appendLine("     */")
        val journals = names.mapNotNull { name -> journalOf(definition, name, scope)?.let { name to it.lines.single() } }
        if (journals.isEmpty()) {
            appendLine("    val $FIELD = ${GeneratedNames.STORYLINE}(${names.size}) { null }")
        } else {
            appendLine("    val $FIELD = ${GeneratedNames.STORYLINE}(${names.size}) { beat ->")
            appendLine("        when (beat) {")
            journals.forEach { (name, line) -> appendLine("            ${numberOf(name)} -> $line") }
            appendLine("            else -> null")
            appendLine("        }")
            appendLine("    }")
        }
        appendLine("    private var ${RoutineCode.STEP_FIELD} = ${RoutineCode.ENDED}")
        appendLine("    private var ${RoutineCode.RUN_FIELD} = 0")
        appendLine()
        appendLine("    /**")
        appendLine("     * The numbers of the story's beats.")
        appendLine("     */")
        appendLine("    object ${GeneratedNames.BEATS} {")
        names.forEachIndexed { index, name -> appendLine("        const val $name = $index") }
        appendLine("    }")
    }

    /**
     * What the journal texts of [definition]'s beats need of its class.
     */
    fun journalCodeOf(definition: ManagerTypeDefinition, scope: BlockScope): BlockCode =
        Storylines.beatNamesOf(definition).mapNotNull { journalOf(definition, it, scope) }.fold(BlockCode.NONE) { code, line -> code + line }

    private fun journalOf(definition: ManagerTypeDefinition, beat: String, scope: BlockScope) =
        definition.events.first { it.trigger.beat == beat }.journal?.ifBlank { null }?.let { ConversationBlockCode.lineOf(it, speaker = null, scope) }

    /**
     * The lines of the update going on with the story: with the next beat once the Blocks of the last have all run, then with those
     * of the one it is at. Each of [calls] is a beat's name with the call of its function; one without Blocks is over at once.
     */
    fun StringBuilder.appendUpdate(calls: List<Pair<String, String>>) {
        appendLine("        if (${RoutineCode.STEP_FIELD} == ${RoutineCode.ENDED} && !$FIELD.isOver) {")
        appendLine("            $FIELD._goOn()")
        RoutineCode.RESTART_LINES.forEach { appendLine("            $it") }
        appendLine("        }")
        appendLine("        when ($FIELD.beat) {")
        calls.forEach { (name, call) -> appendLine("            ${numberOf(name)} -> $call") }
        appendLine("            else -> ${RoutineCode.STEP_FIELD} = ${RoutineCode.ENDED}")
        appendLine("        }")
    }

    private fun numberOf(beat: String) = "${GeneratedNames.BEATS}.$beat"

    /**
     * The line choosing what [block] goes on with, or null where it names no beat of its own storyline.
     */
    fun followingOf(block: StoryBlock, scope: BlockScope): String? = when (block) {
        is StoryBlock.GoToBeat -> block.beat.takeIf { scope.isOwn(Storylines.storylineOf(it, scope.managerTypes) ?: return null) }?.let { "$FIELD._follow(${numberOf(it)})" }
        StoryBlock.EndStory -> "$FIELD._follow(${GeneratedNames.STORYLINE}.OVER)"
    }

    fun missingCommentOf(block: StoryBlock.GoToBeat): String = if (block.beat.isEmpty()) "// Choose the beat this Block goes on with." else "// This storyline has no beat called ${block.beat} to go on with."

    /**
     * [condition] as an expression: false about a beat that doesn't exist, whatever is asked.
     */
    fun condition(condition: ConditionDefinition.Beat, scope: BlockScope): BlockCode {
        val storyline = Storylines.storylineOf(condition.beat, scope.managerTypes) ?: return BlockCode(listOf("false"))
        val function = when (condition.check) {
            BeatCheck.AT -> "isAt"
            BeatCheck.REACHED -> "hasReached"
            BeatCheck.FINISHED -> "hasFinished"
        }
        val isOwn = scope.isOwn(storyline)
        val receiver = if (isOwn) "" else "${scope.managerField(storyline)}."
        val number = if (isOwn) numberOf(condition.beat) else "$storyline.${numberOf(condition.beat)}"
        return BlockCode(listOf("${if (condition.isSo) "" else "!"}$receiver$FIELD.$function($number)"), managers = if (isOwn) emptySet() else setOf(storyline))
    }
}
