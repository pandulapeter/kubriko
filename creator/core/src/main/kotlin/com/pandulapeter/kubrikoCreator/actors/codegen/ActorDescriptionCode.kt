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

import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral

/**
 * The function of `KubrikoWiring` that tells what an Actor is doing, which the game's `CreatorEntryPoint` hands to Kubriko
 * Creator while it plays the game: the name of its state, and the rule that decided it.
 */
public object ActorDescriptionCode {

    /**
     * The function's name.
     */
    public const val FUNCTION: String = "describe"

    /**
     * The name of the function of `CreatorEntryPoint` that calls it.
     */
    public const val ENTRY_POINT_FUNCTION: String = "describeActor"

    /**
     * Whether [wiring], the text of `KubrikoWiring`, has the function, or gets it the next time it is generated, which it
     * isn't once it was changed by hand.
     */
    public fun isProvidedBy(wiring: String): Boolean = "fun $FUNCTION(" in wiring || GeneratedFile.isUnchanged(wiring)

    /**
     * The generated class declaring the states of a family.
     *
     * @param name The class, which every Actor of the family is of.
     * @param hasRules Whether rules decide the state of any of them, so the class has [RuleCode.DECIDING_RULE_PROPERTY].
     */
    internal data class DescribedClass(val name: String, val states: List<String>, val hasRules: Boolean)

    /**
     * The classes of [project] with states, leaving out those of the types [changedByHand]: they may have been changed
     * before their type had states or rules, and naming what they lack would keep the game from compiling.
     */
    internal fun classesOf(project: GeneratedFamilies, changedByHand: Set<String>): List<DescribedClass> {
        val family = project.family
        return family.names.filter { family.parentOf(it) == null && it !in changedByHand }.sorted().mapNotNull { root ->
            val generated = project.of(root)
            generated.features.states.takeIf { it.isNotEmpty() }?.let { states ->
                DescribedClass(
                    name = generated.rootScope.classOf(root),
                    states = states,
                    hasRules = family.familyOf(root).any { RuleCode.rulesOf(it, family, generated::scopeOf).isNotEmpty() },
                )
            }
        }
    }

    /**
     * The function describing the Actors of [classes], and those it needs.
     */
    internal fun StringBuilder.appendFunctions(classes: List<DescribedClass>) {
        appendLine()
        appendLine("    /**")
        appendLine("     * What [actor] is doing, for Kubriko Creator to show while it plays the game: its state, and where the rule that decided")
        appendLine("     * it is among its rules, from 0, if one did; null for an Actor without states.")
        appendLine("     */")
        if (classes.isEmpty()) {
            appendLine("    fun $FUNCTION(actor: Actor): Map<String, String>? = null")
            return
        }
        appendLine("    fun $FUNCTION(actor: Actor): Map<String, String>? = when (actor) {")
        classes.forEach { described ->
            appendLine("        is ${described.name} -> _describe(")
            appendLine("            state = when (actor.${StateNaming.CURRENT_STATE_FIELD}) {")
            described.states.forEach { appendLine("                ${described.name}.${StateNaming.constantOf(it)} -> ${stringLiteral(it)}") }
            appendLine("                else -> null")
            appendLine("            },")
            appendLine("            rule = ${if (described.hasRules) "actor.${RuleCode.DECIDING_RULE_PROPERTY}" else "-1"},")
            appendLine("        )")
        }
        appendLine("        else -> null")
        appendLine("    }")
        appendLine()
        appendLine("    private fun _describe(state: String?, rule: Int): Map<String, String>? = when {")
        appendLine("        state == null -> null")
        appendLine("        rule < 0 -> mapOf(\"state\" to state)")
        appendLine("        else -> mapOf(\"state\" to state, \"rule\" to rule.toString())")
        appendLine("    }")
    }
}
