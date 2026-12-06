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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.scopesOf

/**
 * The rules of the Decide the state Events ([EventType.DECIDE_STATE]): each Switch to Block in them that switches, numbered
 * in the order they are read. A rule switches only if it is above where the state the Actor is in holds (`_heldAt`), and
 * releases the hold if it names that state, then ends the Events, so the first rule reached decides. A Switch to Block anywhere else, even one a
 * rule's switch runs, holds its state at the first rule switching to it ([rankOf]), and a rule switching, or naming the
 * state the Actor is in, hands the state back to the rules.
 */
internal object RuleCode {

    /**
     * A rule: the state it switches to, and whether it is outside every section, so it switches whenever it is reached.
     */
    data class Rule(val state: String, val isUnconditional: Boolean)

    /**
     * The indexes of the Blocks of [event] that are rules, in the scope of its type ([scope]): none outside a Decide the
     * state Event.
     */
    fun ruleIndexesOf(event: EventDefinition, scope: BlockScope): List<Int> {
        if (event.type != EventType.DECIDE_STATE) return emptyList()
        val scopes = scope.forEvent(event).scopesOf(event.blocks)
        return event.blocks.indices.filter { isRule(event.blocks[it], scopes[it]) }
    }

    /**
     * Whether [block], in a Decide the state Event and in its own [scope], is a rule: a Switch to Block that switches,
     * rather than becoming a comment.
     */
    fun isRule(block: BlockDefinition, scope: BlockScope): Boolean = block is BlockDefinition.SwitchState && StateCode.switches(block, scope)

    /**
     * The rules of the Actors of [typeName]: those of the Decide the state Events of the type, or of its nearest
     * ancestor in [family] that has any, since a child's replace its parent's, each in the scope of the type declaring it
     * ([scopeOf]).
     */
    fun rulesOf(typeName: String, family: ActorTypeFamily, scopeOf: (String) -> BlockScope): List<Rule> = (listOf(typeName) + family.ancestorsOf(typeName)).firstNotNullOfOrNull { type ->
        family.definitionOf(type)?.events?.filter { it.type == EventType.DECIDE_STATE }?.takeIf { it.isNotEmpty() }?.flatMap { event ->
            val nesting = BlockNesting.of(event.blocks).first
            ruleIndexesOf(event, scopeOf(type)).map { index -> Rule((event.blocks[index] as BlockDefinition.SwitchState).state, nesting[index].depth == 0) }
        }
    }.orEmpty()

    /**
     * The types inheriting from [typeName] in [family] whose rules ([rulesOf]) differ from [rules], with theirs.
     */
    fun otherRulesOf(typeName: String, family: ActorTypeFamily, scopeOf: (String) -> BlockScope, rules: List<Rule>): List<Pair<String, List<Rule>>> =
        family.descendantsOf(typeName).mapNotNull { name -> rulesOf(name, family, scopeOf).takeIf { it != rules }?.let { name to it } }

    /**
     * The rule at [position], switching to [state] through [switch]: it switches unless the state the Actor is in is held at
     * or above it, hands a held [state] back to the rules without switching, so it keeps the Actor it carries, and ends the
     * Events either way.
     */
    fun ruleOf(switch: BlockCode, position: Int, state: String): BlockCode = switch.copy(
        lines = listOf("if ($position < $HELD_FIELD) {") +
            switch.lines.map { "$INDENT$it" } +
            listOf(
                "} else if (${StateNaming.CURRENT_STATE_FIELD} == ${StateNaming.constantOf(state)}) {",
                "$INDENT$RELEASE_LINE",
                "}",
                "return",
            ),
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
     * The parameter of the switch telling it a rule switches.
     */
    const val BY_RULE_PARAMETER: String = "byRule"

    private const val INDENT = "    "
    private const val HELD_FIELD = "_heldAt"
    private const val RANK_FUNCTION = "_rankOf"
    private const val NOT_HELD = "Int.MAX_VALUE"

    /**
     * The line handing the state back to the rules.
     */
    const val RELEASE_LINE: String = "$HELD_FIELD = $NOT_HELD"

    /**
     * The line of the switch holding the state switched to, unless a rule switches, which hands it back to the rules.
     */
    const val HOLD_LINE: String = "$HELD_FIELD = if ($BY_RULE_PARAMETER) $NOT_HELD else $RANK_FUNCTION(state)"
}
