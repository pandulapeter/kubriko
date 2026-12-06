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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.StateNaming

/**
 * The rules of the Decide the state Events ([EventType.DECIDE_STATE]): each Switch to Block in them, numbered in the order
 * they are read. A rule switches only if it is above where the state the Actor is in holds (`_heldAt`), then ends the
 * Events, so the first rule reached decides. A Switch to Block anywhere else holds its state at the first rule switching
 * to it ([rankOf]), and a rule switching hands the state back to the rules.
 */
internal object RuleCode {

    /**
     * A rule: the state it switches to, and whether it is outside every section, so it switches whenever it is reached.
     */
    data class Rule(val state: String, val isUnconditional: Boolean)

    /**
     * The rules of [events] in the order they are read, those switching to one of [stateNames].
     */
    fun rulesOf(events: List<EventDefinition>, stateNames: Collection<String>): List<Rule> = events.filter { it.type == EventType.DECIDE_STATE }.flatMap { event ->
        val nesting = BlockNesting.of(event.blocks).first
        event.blocks.mapIndexedNotNull { index, block ->
            (block as? BlockDefinition.SwitchState)?.takeIf { isRule(it, stateNames) }?.let { Rule(it.state, nesting[index].depth == 0) }
        }
    }

    /**
     * The rules of the Actors of [typeName] among [stateNames]: those of the Decide the state Events of the type, or of its
     * nearest ancestor in [family] that has any, since a child's replace its parent's.
     */
    fun rulesOf(typeName: String, family: ActorTypeFamily, stateNames: Collection<String>): List<Rule> = rulesOf(
        (listOf(typeName) + family.ancestorsOf(typeName)).firstNotNullOfOrNull { type ->
            family.definitionOf(type)?.events?.filter { it.type == EventType.DECIDE_STATE }?.takeIf { it.isNotEmpty() }
        }.orEmpty(),
        stateNames,
    )

    /**
     * The types inheriting from [typeName] in [family] whose rules ([rulesOf]) differ from [rules], with theirs.
     */
    fun otherRulesOf(typeName: String, family: ActorTypeFamily, stateNames: Collection<String>, rules: List<Rule>): List<Pair<String, List<Rule>>> =
        family.descendantsOf(typeName).mapNotNull { name -> rulesOf(name, family, stateNames).takeIf { it != rules }?.let { name to it } }

    /**
     * Whether [block] in a Decide the state Event is a rule: one switching to one of [stateNames].
     */
    fun isRule(block: BlockDefinition, stateNames: Collection<String>): Boolean = block is BlockDefinition.SwitchState && block.state in stateNames && StateNaming.isValid(block.state)

    /**
     * The rule at [position], whose switch is [switch]: it switches unless the state is held at or above it, and ends the
     * Events either way.
     */
    fun ruleOf(switch: BlockCode, position: Int): BlockCode = switch.copy(
        lines = listOf("if ($position < $HELD_FIELD) {") + switch.lines.map { "$INDENT$it" } + listOf("$INDENT$HELD_FIELD = $NOT_HELD", "}", "return"),
    )

    /**
     * Where a state a Switch to Block switches to holds among [rules]: at the first rule switching to it, or, for one no rule
     * switches to, at the first rule outside every section, or below every rule.
     */
    fun rankOf(state: String, rules: List<Rule>): Int =
        rules.indexOfFirst { it.state == state }.takeIf { it >= 0 } ?: rules.indexOfFirst { it.isUnconditional }.takeIf { it >= 0 } ?: rules.size

    /**
     * The field holding where the state the Actor is in holds among the rules, and the function telling it for a state
     * switched to, for [states] and the rules of each final class: [rules] for the class itself and every other, and
     * [otherRules] by class name for those differing. The field has [visibility], since a family's children write it from
     * rules of their own.
     */
    fun StringBuilder.appendHolding(states: List<String>, rules: List<Rule>, otherRules: List<Pair<String, List<Rule>>>, visibility: String) {
        appendLine()
        appendLine("    /**")
        appendLine("     * Where the state the Actor is in holds among the rules deciding it: only a rule above it switches.")
        appendLine("     */")
        appendLine("    $visibility var $HELD_FIELD = $NOT_HELD")
        appendLine()
        if (otherRules.isEmpty()) {
            appendLine("    private fun $RANK_FUNCTION(state: Int): Int = when (state) {")
            appendRanks(states, rules, indent = "        ")
            appendLine("    }")
            return
        }
        appendLine("    private fun $RANK_FUNCTION(state: Int): Int = when (this) {")
        otherRules.forEach { (className, classRules) ->
            appendLine("        is $className -> when (state) {")
            appendRanks(states, classRules, indent = "            ")
            appendLine("        }")
        }
        appendLine("        else -> when (state) {")
        appendRanks(states, rules, indent = "            ")
        appendLine("        }")
        appendLine("    }")
    }

    private fun StringBuilder.appendRanks(states: List<String>, rules: List<Rule>, indent: String) {
        states.forEach { appendLine("$indent${StateNaming.constantOf(it)} -> ${rankOf(it, rules)}") }
        appendLine("${indent}else -> ${rules.size}")
    }

    /**
     * The line of the switch holding the state switched to.
     */
    fun holdLineOf(state: String): String = "$HELD_FIELD = $RANK_FUNCTION($state)"

    private const val INDENT = "    "
    private const val HELD_FIELD = "_heldAt"
    private const val RANK_FUNCTION = "_rankOf"
    private const val NOT_HELD = "Int.MAX_VALUE"
}
