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

import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.StoryReading
import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendNumberTextFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.NUMBER_TEXT_FUNCTION
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral

/**
 * The function of `KubrikoWiring` that tells where the story is, which the game's `CreatorEntryPoint` hands to Kubriko Creator
 * while it plays the game: the beat each storyline is at, its facts, and what is being said, as [StoryReading] reads them.
 */
public object GameDescriptionCode {

    /**
     * The name of the function, and of that of `CreatorEntryPoint` that calls it.
     */
    public const val FUNCTION: String = "describeGame"

    /**
     * Whether [wiring], the text of `KubrikoWiring`, has the function, or gets it the next time it is generated, which it
     * isn't once it was changed by hand.
     */
    public fun isProvidedBy(wiring: String): Boolean = "fun $FUNCTION(" in wiring || GeneratedFile.isUnchanged(wiring)

    /**
     * Whether the functions of [managerTypes] look a Manager up.
     */
    internal fun usesGet(managerTypes: List<ManagerTypeDefinition>) = storylinesOf(managerTypes).isNotEmpty()

    private fun storylinesOf(managerTypes: List<ManagerTypeDefinition>) = managerTypes.filter { Storylines.beatNamesOf(it).isNotEmpty() }.sortedBy { it.name }

    /**
     * The function describing the storylines among [managerTypes], and the conversations if the project has any, and those it needs.
     */
    internal fun StringBuilder.appendFunctions(managerTypes: List<ManagerTypeDefinition>, hasConversations: Boolean) {
        val storylines = storylinesOf(managerTypes)
        appendLine()
        appendLine("    /**")
        appendLine("     * Where the story is in [kubriko], for Kubriko Creator to show while it plays the game, or null for a game without one.")
        appendLine("     */")
        if (storylines.isEmpty() && !hasConversations) {
            appendLine("    fun $FUNCTION(kubriko: Kubriko): Map<String, String>? = null")
            return
        }
        appendLine("    fun $FUNCTION(kubriko: Kubriko): Map<String, String>? = buildMap {")
        storylines.forEach { storyline ->
            appendLine("        kubriko.get<${storyline.name}>().let { story ->")
            appendLine("            put(${stringLiteral(StoryReading.BEAT + storyline.name)}, story.${StorylineCode.BEAT_NAME})")
            storyline.properties.forEach { fact ->
                textOf(fact)?.let { appendLine("            put(${stringLiteral(StoryReading.factKey(storyline.name, fact.name))}, story.${fact.name}$it)") }
            }
            appendLine("        }")
        }
        if (hasConversations) {
            appendLine("        val conversations = ${ConversationsCode.lookup("kubriko")}")
            appendLine("        if (conversations.conversation.isNotEmpty()) {")
            appendLine("            put(\"${StoryReading.CONVERSATION}\", conversations.conversation)")
            appendLine("            conversations.line?.let { line ->")
            appendLine("                line.speaker?.let { put(\"${StoryReading.SPEAKER}\", it.name) }")
            appendLine("                put(\"${StoryReading.LINE}\", line.text)")
            appendLine("            }")
            appendLine("            conversations.choices.forEachIndexed { index, choice -> put(\"${StoryReading.CHOICE}\" + index, choice.text) }")
            appendLine("        }")
        }
        appendLine("    }")
        if (storylines.any { storyline -> storyline.properties.any { it is PropertyDefinition.Number || it is PropertyDefinition.NumberList } }) appendNumberTextFunction("private")
    }

    /**
     * What makes a text of the value of [fact], or null for a kind a story has no use for.
     */
    private fun textOf(fact: PropertyDefinition): String? = when (fact) {
        is PropertyDefinition.Number -> ".$NUMBER_TEXT_FUNCTION()"
        is PropertyDefinition.Toggle -> ".toString()"
        is PropertyDefinition.NumberList -> ".joinToString { it.$NUMBER_TEXT_FUNCTION() }"
        is PropertyDefinition.TextList -> ".joinToString()"
        is PropertyDefinition.Text, is PropertyDefinition.ActorType, is PropertyDefinition.Sound, is PropertyDefinition.Music, is PropertyDefinition.Scene -> ""
        is PropertyDefinition.Color, is PropertyDefinition.Key, is PropertyDefinition.Actor, is PropertyDefinition.Place -> null
    }
}
