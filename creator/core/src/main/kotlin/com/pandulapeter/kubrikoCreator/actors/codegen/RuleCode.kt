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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.scopesOf
import kotlin.math.roundToLong

/**
 * The rules of the Decide the state Events ([EventType.DECIDE_STATE]): each Switch to Block in them that switches, numbered
 * in the order they are read. A rule switches only if it is above where the state the Actor is in holds (`_heldAt`), and
 * releases the hold if it names that state, then ends the Events, so the first rule reached decides. A Switch to Block anywhere else, even one a
 * rule's switch runs, holds its state at the first rule switching to it ([rankOf]), and a rule switching, or naming the
 * state the Actor is in, hands the state back to the rules. In a family, the rules of each group are a function of their own
 * ([RuleGroupCode]).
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
     * The rules of the Actors of [typeName], every group's in order ([RuleGroupCode]), each in the scope of the type
     * declaring it ([scopeOf]).
     */
    fun rulesOf(typeName: String, family: ActorTypeFamily, scopeOf: (String) -> BlockScope): List<Rule> = RuleGroupCode(family, scopeOf).rulesOf(typeName)

    /**
     * How the rules of an Event are numbered: from [first], as `_first` plus it where [isGrouped] (a family's group of rules,
     * [RuleGroupCode]), with [parentRules] rules where a Run the parent's Event Block stands.
     */
    data class Numbering(val first: Int = 0, val isGrouped: Boolean = false, val parentRules: Int = 0) {
        fun positionOf(index: Int): String = when {
            !isGrouped -> index.toString()
            index == 0 -> RuleGroupCode.FIRST_PARAMETER
            else -> "${RuleGroupCode.FIRST_PARAMETER} + $index"
        }
    }

    /**
     * Where the rules of [blocks] of an Event of [eventType], in their [scopes], are among the Actor's: those of the rules
     * themselves, and those of the parent's rules that a Run the parent's Event Block of a group runs, which [parentEventCall]
     * calls, by their indexes, and how many rules they make.
     */
    fun positionsOf(blocks: List<BlockDefinition>, scopes: List<BlockScope>, eventType: EventType, numbering: Numbering, parentEventCall: String?): Positions {
        if (eventType != EventType.DECIDE_STATE) return Positions(emptyMap(), emptyMap(), 0)
        var count = numbering.first
        val rules = HashMap<Int, String>()
        val parents = HashMap<Int, String>()
        blocks.indices.forEach { index ->
            when {
                isRule(blocks[index], scopes[index]) -> rules[index] = numbering.positionOf(count++)
                numbering.isGrouped && parentEventCall != null && blocks[index] == BlockDefinition.RunParentEvent -> {
                    parents[index] = numbering.positionOf(count)
                    count += numbering.parentRules
                }
            }
        }
        return Positions(rules, parents, count - numbering.first)
    }

    /**
     * What [positionsOf] tells: the positions of the rules and of the parent's rules by the indexes of their Blocks, and
     * how many rules they make.
     */
    class Positions(val rules: Map<Int, String>, val parentRules: Map<Int, String>, val count: Int)

    /**
     * [events], all of one function, with a Decide the state Event's of one group together, in the order the groups first
     * appear, as a type without a family reads them ([RuleGroupCode.groupsOf]).
     */
    fun inGroupOrder(events: List<EventDefinition>): List<EventDefinition> {
        val groups = events.map { it.trigger.group }.distinct()
        return if (groups.size < 2) events else events.sortedBy { groups.indexOf(it.trigger.group) }
    }

    /**
     * The types inheriting from [typeName] in [family] whose rules ([rulesOf]) differ from [rules], with theirs.
     */
    fun otherRulesOf(typeName: String, family: ActorTypeFamily, scopeOf: (String) -> BlockScope, rules: List<Rule>): List<Pair<String, List<Rule>>> =
        family.descendantsOf(typeName).mapNotNull { name -> rulesOf(name, family, scopeOf).takeIf { it != rules }?.let { name to it } }

    /**
     * Whether a rule of [typeName], or, for a family's base class ([isFamily]), of a type inheriting from it, keeps the
     * Actor in its state for a minimum time ([minimumTimeLineOf]).
     */
    fun keepsStates(typeName: String, family: ActorTypeFamily, scopeOf: (String) -> BlockScope, isFamily: Boolean): Boolean =
        (listOf(typeName) + if (isFamily) family.descendantsOf(typeName) else emptyList()).any { name ->
            family.definitionOf(name)?.events.orEmpty().any { event ->
                ruleIndexesOf(event, scopeOf(name)).any { (event.blocks[it] as BlockDefinition.SwitchState).keepsState }
            }
        }

    /**
     * Whether a rule among [events] of a class, in its [scope], keeps the state for a minimum time, so its rules check it.
     */
    fun keepsStatesIn(events: List<EventDefinition>, scope: BlockScope): Boolean = events.any { event ->
        ruleIndexesOf(event, scope).any { (event.blocks[it] as BlockDefinition.SwitchState).keepsState }
    }

    private val BlockDefinition.SwitchState.keepsState get() = minimumSeconds != null && (minimumSeconds as? NumberValue.Fixed)?.value != 0f

    /**
     * The lines of the rule at [position] whose switch is [switch] keeping the Actor in the state it switched to for its
     * minimum time, if it has one, from every rule from it down: only when its switch entered the state, so a rule keeping
     * the Actor where it is doesn't start the time again, however little time the frame took.
     */
    fun minimumTimeLinesOf(switch: BlockDefinition.SwitchState, scope: BlockScope, position: String): List<String> {
        val seconds = switch.minimumSeconds?.takeIf { switch.keepsState } ?: return emptyList()
        val milliseconds = if (seconds is NumberValue.Fixed) {
            (seconds.value * 1000).roundToLong().coerceAtLeast(0).toString()
        } else {
            "(${NumberValueCode.float(seconds, scope)} * 1000f + 0.5f).toLong()"
        }
        return listOf(
            "if (${StateNaming.CURRENT_STATE_FIELD} == ${StateNaming.constantOf(switch.state)} && $ENTERED_FIELD) {",
            "$INDENT$MINIMUM_TIME_FIELD = $milliseconds",
            "$INDENT$KEPT_FIELD = $position",
            "}",
        )
    }

    /**
     * The fields keeping the Actor in a state a rule switched it to for that rule's minimum time, with [visibility], since
     * a family's children set them from rules of their own. The time in the state is [TimeInStateCode]'s.
     */
    fun StringBuilder.appendKeeping(visibility: String) {
        appendLine()
        appendLine("    /**")
        appendLine("     * How long the rules from a rule down leave the Actor in its state, in milliseconds, that rule, and whether a")
        appendLine("     * switch entered the state since the rules began deciding.")
        appendLine("     */")
        appendLine("    $visibility var $MINIMUM_TIME_FIELD = 0L")
        appendLine("    $visibility var $KEPT_FIELD = $NOT_HELD")
        appendLine("    $visibility var $ENTERED_FIELD = false")
    }

    /**
     * The lines of the update letting every rule decide again once a minimum time passed, after [TimeInStateCode.COUNT_LINE],
     * and making [call] to the rules.
     */
    fun keptCallLinesOf(call: String): List<String> = listOf(
        "if (${TimeInStateCode.FIELD} >= $MINIMUM_TIME_FIELD) $KEPT_FIELD = $NOT_HELD",
        "$ENTERED_FIELD = false",
        call,
    )

    /**
     * The lines of the switch ending any minimum time, after [TimeInStateCode.RESET_LINE].
     */
    val STATE_CHANGED_LINES: List<String> = listOf("$MINIMUM_TIME_FIELD = 0L", "$KEPT_FIELD = $NOT_HELD", "$ENTERED_FIELD = true")

    /**
     * The rule at [position], switching to [state] through [switch], followed by [minimumTimeLines]: it switches unless the
     * state the Actor is in is held at or above it, or, among rules that [keepStates], kept there by a rule at or above it
     * (by one above it where [state] [isCarrying], since the minimum time keeps the state and not the Actor it carries), hands a held [state]
     * back to the rules without switching, so it keeps the Actor it carries, notes itself as what decided the state where the
     * Actor is in it then, if it [isNoted], and ends the Events either way, telling the groups of rules after it that it
     * decided where it [isGrouped].
     */
    fun ruleOf(
        switch: BlockCode,
        position: String,
        state: String,
        minimumTimeLines: List<String>,
        keepStates: Boolean,
        isCarrying: Boolean,
        isGrouped: Boolean,
        isNoted: Boolean,
    ): BlockCode = switch.copy(
        lines = listOf(if (keepStates) "if ($position < $HELD_FIELD && $position ${if (isCarrying) "<=" else "<"} $KEPT_FIELD) {" else "if ($position < $HELD_FIELD) {") +
            (switch.lines + minimumTimeLines).map { "$INDENT$it" } +
            listOfNotNull(
                "} else if (${StateNaming.CURRENT_STATE_FIELD} == ${StateNaming.constantOf(state)}) {",
                "$INDENT$RELEASE_LINE",
                "}",
                "if (${StateNaming.CURRENT_STATE_FIELD} == ${StateNaming.constantOf(state)}) $DECIDED_BY_FIELD = $position".takeIf { isNoted },
                RuleGroupCode.DECIDED_LINE.takeIf { isGrouped },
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
     * The fields holding where the state the Actor is in holds among the rules and which of them chose it, and the function telling it for a state
     * switched to, for [states] and the rules of each final class: [rules] for the class itself and every other, and
     * [otherRules] by class name for those differing. The fields have [visibility], since a family's children write them from
     * rules of their own.
     */
    fun StringBuilder.appendHolding(states: List<String>, rules: List<Rule>, otherRules: List<Pair<String, List<Rule>>>, visibility: String) {
        appendLine()
        appendLine("    /**")
        appendLine("     * Where the state the Actor is in holds among the rules deciding it: only a rule above it switches, and the last rule")
        appendLine("     * that chose it.")
        appendLine("     */")
        appendLine("    $visibility var $HELD_FIELD = $NOT_HELD")
        appendLine("    $visibility var $DECIDED_BY_FIELD = $NO_RULE")
        appendLine()
        appendLine("    /**")
        appendLine("     * Where the rule that decided the state the Actor is in is among its rules, from 0, or $NO_RULE if none did, for Kubriko Creator")
        appendLine("     * to show.")
        appendLine("     */")
        appendLine("    val $DECIDING_RULE_PROPERTY get() = if ($HELD_FIELD == $NOT_HELD) $DECIDED_BY_FIELD else $NO_RULE")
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

    /**
     * The field a rule notes itself in, which a family's base class has for its children.
     */
    const val DECIDED_BY_FIELD: String = "_decidedBy"
    private const val NO_RULE = "-1"
    private const val RANK_FUNCTION = "_rankOf"
    private const val NOT_HELD = "Int.MAX_VALUE"
    private const val MINIMUM_TIME_FIELD = "_minimumTimeInState"
    private const val KEPT_FIELD = "_keptAt"
    private const val ENTERED_FIELD = "_hasEnteredState"

    /**
     * The property telling which rule decided the state the Actor is in, which only a class whose Actors have rules has.
     */
    const val DECIDING_RULE_PROPERTY: String = "_decidingRule"

    /**
     * The line of the switch forgetting the rule that chose the state being left, which the rule choosing the new one, if
     * any, writes over.
     */
    const val STATE_LEFT_LINE: String = "$DECIDED_BY_FIELD = $NO_RULE"

    /**
     * The line handing the state back to the rules.
     */
    const val RELEASE_LINE: String = "$HELD_FIELD = $NOT_HELD"

    /**
     * The line of the switch holding the state switched to, unless a rule switches, which hands it back to the rules.
     */
    const val HOLD_LINE: String = "$HELD_FIELD = if ($BY_RULE_PARAMETER) $NOT_HELD else $RANK_FUNCTION(state)"
}
