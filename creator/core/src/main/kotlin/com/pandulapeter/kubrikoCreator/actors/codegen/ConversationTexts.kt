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

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeNaming
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.templateLiteral
import com.pandulapeter.kubrikoCreator.actors.scopesOf
import java.security.MessageDigest

/**
 * What the player reads in conversations as string resources of the game, so that a translator adds `values-hu/` beside them. A
 * text's key is made of the text itself, as gettext does: a rename touches no translation, and an edited text asks for its own again.
 */
internal object ConversationTexts {
    const val PLAYER = "You"
    private const val MAXIMUM_WORDS_LENGTH = 32

    /**
     * What a formatted resource takes for one of its values: a text saying it itself can't be one.
     */
    private val VALUE = Regex("%[0-9]+\\$[ds]")
    private val UNNAMED = Regex("[^a-z0-9]+")

    /**
     * The key of [text], or null for one that can't be a resource, which is shown as it is written.
     */
    fun keyOf(text: String): String? = if (text.isBlank() || VALUE.containsMatchIn(text)) null else keyOfResource(text)

    /**
     * The key of the text [source] became [template] of, or null as for [keyOf].
     */
    fun keyOf(source: String, template: BlockCodeGenerator.TemplateLiteral): String? = if (source.isBlank() || VALUE.containsMatchIn(source)) null else keyOfResource(template.resourceText)

    private fun keyOfResource(text: String): String {
        val words = text.lowercase().replace(UNNAMED, "_").trim('_').take(MAXIMUM_WORDS_LENGTH).trimEnd('_')
        val hash = MessageDigest.getInstance("SHA-256").digest(text.encodeToByteArray()).take(5).joinToString("") { "%02x".format(it) }
        return listOf("text", words, hash).filter { it.isNotEmpty() }.joinToString("_")
    }

    /**
     * The file of everything the Events of [said] say, each list with what its Blocks see, and what the members of [cast] are called.
     */
    fun generate(said: List<Pair<BlockScope, List<EventDefinition>>>, cast: List<CastMemberDefinition>): String {
        val texts = sortedMapOf<String, String>()
        fun add(text: String) = keyOf(text)?.let { texts[it] = text }
        said.forEach { (scope, events) ->
            events.mapNotNull { event -> event.journal?.takeIf { event.type == EventType.BEAT } }.forEach { journal ->
                val template = templateLiteral(journal, scope)
                keyOf(journal, template)?.let { texts[it] = template.resourceText }
            }
        }
        said.flatMap { (scope, events) -> events.map { scope.forEvent(it) to it.blocks } }.forEach { (eventScope, blocks) ->
            val scopes = eventScope.scopesOf(blocks)
            blocks.forEachIndexed { index, block ->
                val text = when (block) {
                    is ConversationBlock.Say -> block.text
                    is ConversationBlock.Choice -> block.text
                    is ConversationBlock.SayAloud -> block.text
                    else -> return@forEachIndexed
                }
                if (block is ConversationBlock.Say && block.speaker == Speaker.Player) add(PLAYER)
                if (block is ConversationBlock.Say && block.speaker == Speaker.Other) add(BlockTypeNaming.wordsOf(eventScope.otherActor?.actorType.orEmpty()))
                val template = templateLiteral(text, scopes[index])
                keyOf(text, template)?.let { texts[it] = template.resourceText }
            }
        }
        cast.forEach { add(ConversationsCode.shownNameOf(it)) }
        return GeneratedFile.withXmlHeader(
            buildString {
                appendLine("<resources>")
                texts.forEach { (key, text) -> appendLine("    <string name=\"$key\">${escaped(text)}</string>") }
                appendLine("</resources>")
            },
        )
    }

    /**
     * [text] as Compose reads it back from its resources, without the characters XML can't have.
     */
    private fun escaped(text: String) = buildString {
        text.forEachIndexed { index, character ->
            when {
                character == '&' -> append("&amp;")
                character == '<' -> append("&lt;")
                character == '>' -> append("&gt;")
                character == '\\' -> append("\\\\")
                character == '\n' -> append("\\n")
                character == '\t' -> append("\\t")
                character == '\r' -> append("\\u000d")
                character < ' ' || character == '\uFFFE' || character == '\uFFFF' -> Unit
                character.isHighSurrogate() -> if (text.getOrNull(index + 1)?.isLowSurrogate() == true) append(character)
                character.isLowSurrogate() -> if (text.getOrNull(index - 1)?.isHighSurrogate() == true) append(character)
                else -> append(character)
            }
        }
    }
}
