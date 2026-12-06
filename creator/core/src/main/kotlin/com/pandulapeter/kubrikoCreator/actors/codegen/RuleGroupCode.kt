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
import com.pandulapeter.kubrikoCreator.actors.RuleGroupNaming
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.scopesOf

/**
 * The groups of rules of the Decide the state Events of a family ([EventDefinition.group]), as the hooks its classes
 * override: one per group, taking where its rules start among those of the Actor's class (`_first`), since a child's rules
 * before them, or a group of its own above them, move them down. The family's topmost class decides the state by calling
 * them in order until a rule decides it (`_isDecided`), and a class whose type has Decide the state Events of its own
 * calls them in its order instead. A Run the parent's Event Block among a group's rules runs the parent's rules of the
 * group where it stands. A type without a family has one function holding every group's rules in order ([RuleCode]).
 *
 * @param scopeOf The scope of each type of [family], which tells which of its Switch to Blocks are rules.
 */
internal class RuleGroupCode(
    private val family: ActorTypeFamily,
    private val scopeOf: (String) -> BlockScope,
) {
    /**
     * The groups of rules of [typeName], in the order they are read ([ActorTypeFamily.ruleGroupsOf]), leaving out those no
     * function can be named after.
     */
    fun groupsOf(typeName: String): List<String?> = family.ruleGroupsOf(typeName).filter { it == null || RuleGroupNaming.isValid(it) }

    /**
     * The rules deciding the state of the Actors of [typeName], every group's in order.
     */
    fun rulesOf(typeName: String): List<RuleCode.Rule> = groupsOf(typeName).flatMap { rulesOf(typeName, it) }

    /**
     * The rules of [group] of [typeName]: those of its own Events of the group, with its parent's where a Run the parent's
     * Event Block among them stands, or, if it has none, its parent's.
     */
    fun rulesOf(typeName: String, group: String?): List<RuleCode.Rule> {
        val parentRules by lazy(LazyThreadSafetyMode.NONE) { parentRulesOf(typeName, group) }
        val own = ownEventsOf(typeName).filter { it.trigger.group == group }.ifEmpty { return parentRules }
        val parentCall = family.parentOf(typeName)?.let { hookOf(group).call }
        return own.flatMap { event ->
            val scopes = scopeOf(typeName).forEvent(event).scopesOf(event.blocks)
            val nesting = BlockNesting.of(event.blocks).first
            // The same positions the hooks are generated with, so the rules and the hooks count them alike.
            val positions = RuleCode.positionsOf(event.blocks, scopes, event.type, RuleCode.Numbering(isGrouped = true, parentRules = parentRules.size), parentCall)
            event.blocks.indices.flatMap { index ->
                val isUnconditional = nesting[index].depth == 0
                when (index) {
                    in positions.rules -> listOf(RuleCode.Rule((event.blocks[index] as BlockDefinition.SwitchState).state, isUnconditional))
                    in positions.parentRules -> parentRules.map { it.copy(isUnconditional = it.isUnconditional && isUnconditional) }
                    else -> emptyList()
                }
            }
        }
    }

    /**
     * The rules of [group] of the parent of [typeName], which its Run the parent's Event Blocks of the group run.
     */
    fun parentRulesOf(typeName: String, group: String?): List<RuleCode.Rule> = family.parentOf(typeName)?.let { rulesOf(it, group) }.orEmpty()

    /**
     * Whether [typeName] has Decide the state Events of its own, so its class calls the groups in its own order.
     */
    fun decidesOwnWay(typeName: String): Boolean = ownEventsOf(typeName).isNotEmpty()

    /**
     * Whether a rule of [typeName]'s family keeps the Actor in its state for a minimum time, so every group's rules check it.
     */
    fun keepsStates(typeName: String): Boolean = RuleCode.keepsStates(family.rootOf(typeName), family, scopeOf, isFamily = true)

    private fun ownEventsOf(typeName: String) = family.definitionOf(typeName)?.events.orEmpty().filter(::isGenerated)

    /**
     * The function deciding the state of the Actors of [typeName] with [modifiers], calling each group's hook with where its
     * rules start, and, in the topmost class ([isRoot]), the field telling whether a rule decided.
     */
    fun StringBuilder.appendDecider(typeName: String, modifiers: String, isRoot: Boolean) {
        if (isRoot) {
            appendLine()
            appendLine("    /**")
            appendLine("     * Whether a rule decided the state on this frame, which ends the groups of rules after it.")
            appendLine("     */")
            appendLine("    protected var $DECIDED_FIELD = false")
        }
        appendLine()
        appendLine("    $modifiers fun $DECIDER {")
        appendLine("        $DECIDED_FIELD = false")
        var first = 0
        groupsOf(typeName).forEachIndexed { index, group ->
            if (index > 0) appendLine("        $STOP_LINE")
            appendLine("        ${hookOf(group).call.replace("($FIRST_PARAMETER)", "($first)")}")
            first += rulesOf(typeName, group).size
        }
        appendLine("    }")
    }

    companion object {

        /**
         * The hook of the rules of [group] in a family's classes.
         */
        fun hookOf(group: String?): EventFunctions.Function {
            val name = EventFunctions.DECIDE_STATE + RuleGroupNaming.suffixOf(group)
            return EventFunctions.Function("$name($FIRST_PARAMETER: Int)", "$name($FIRST_PARAMETER)")
        }

        /**
         * The lines of a Run the parent's Event Block among the rules of a group, whose call to the parent's hook is
         * [parentCall], running the parent's rules of the group from [position] and ending the group if one decided.
         */
        fun parentRulesLinesOf(parentCall: String, position: String): List<String> =
            listOf(parentCall.replace("($FIRST_PARAMETER)", "($position)"), STOP_LINE)

        private fun isGenerated(event: EventDefinition) =
            event.type == EventType.DECIDE_STATE && event.trigger.group?.let(RuleGroupNaming::isValid) != false

        /**
         * Where the rules of a group's hook start among those of the Actor's class.
         */
        const val FIRST_PARAMETER: String = "_first"

        /**
         * The line a rule of a group ends the Events with, telling the groups after it that it decided.
         */
        const val DECIDED_LINE: String = "_isDecided = true"

        /**
         * The call deciding the state in a family's classes.
         */
        const val DECIDER: String = "_decideState()"

        private const val DECIDED_FIELD = "_isDecided"
        private const val STOP_LINE = "if ($DECIDED_FIELD || $REMOVED_FIELD) return"
    }
}
