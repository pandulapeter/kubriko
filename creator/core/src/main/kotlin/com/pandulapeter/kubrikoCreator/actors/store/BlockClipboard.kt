/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.project.ProjectFormat
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/**
 * Blocks and Events as the text they are on the system clipboard, so that they can go to another Event, type, or project: written as
 * the type files hold them ([DefinitionJson]), so that they can be pasted into one of those or into a chat with the AI too.
 */
public object BlockClipboard {
    private const val KIND = "kubrikoCreator"
    private const val BLOCKS = "blocks"
    private const val EVENT = "event"

    private const val VERSION = "formatVersion"

    /**
     * The longest text that is read, and how deep what it holds may be nested, since whatever is on the clipboard is parsed as
     * soon as a menu opens.
     */
    private const val MAXIMUM_LENGTH = 20_000_000
    private const val MAXIMUM_DEPTH = 256
    private const val START_LENGTH = 100

    private val blocksSerializer = ListSerializer(BlockDefinition.serializer())

    /**
     * What a text of the clipboard that was copied in Kubriko Creator holds.
     */
    public sealed interface Content {

        /**
         * One or more Blocks of an Event.
         */
        public data class Blocks(val blocks: List<BlockDefinition>) : Content

        /**
         * One Event with everything in it.
         */
        public data class Event(val event: EventDefinition) : Content

        /**
         * Something this Kubriko Creator can't read right, since a newer one with another format ([ProjectFormat]) copied it.
         */
        public data object Newer : Content

        /**
         * Something that can't be read: cut off, changed by hand, or of a kind this Kubriko Creator doesn't know.
         */
        public data object Unreadable : Content
    }

    /**
     * The text of [blocks].
     */
    public fun textOf(blocks: List<BlockDefinition>): String = textOf(BLOCKS, JsonObject(mapOf(BLOCKS to DefinitionJson.json.encodeToJsonElement(blocksSerializer, blocks))))

    /**
     * The text of [event].
     */
    public fun textOf(event: EventDefinition): String = textOf(EVENT, JsonObject(mapOf(EVENT to DefinitionJson.json.encodeToJsonElement(EventDefinition.serializer(), event))))

    /**
     * Whether [text], made by [textOf], is one that [read] takes, so that nothing is cut that couldn't be pasted again.
     */
    public fun canBeRead(text: String): Boolean = text.length <= MAXIMUM_LENGTH && !isTooDeep(text)

    /**
     * What [text] holds, or null when that isn't something copied in Kubriko Creator. A text of the version before they were
     * written says none, and counts as this one's. It takes a while for a long one, so it isn't for the main thread.
     */
    public fun read(text: String): Content? {
        val content = if (KIND in text && canBeRead(text)) parsed(text) else null
        return content ?: Content.Unreadable.takeIf { isCopied(text) }
    }

    private fun parsed(text: String): Content? = try {
        (DefinitionJson.json.parseToJsonElement(text) as? JsonObject)?.let { content ->
            val kind = (content[KIND] as? JsonPrimitive)?.content
            when {
                kind != null && ((content[VERSION] as? JsonPrimitive)?.intOrNull ?: 0) > ProjectFormat.CURRENT_VERSION -> Content.Newer
                kind == BLOCKS -> content[BLOCKS]
                    ?.let { DefinitionJson.json.decodeFromJsonElement(blocksSerializer, it) }
                    ?.takeIf { it.isNotEmpty() }
                    ?.let(Content::Blocks)
                kind == EVENT -> content[EVENT]?.let { DefinitionJson.json.decodeFromJsonElement(EventDefinition.serializer(), it) }?.let(Content::Event)
                else -> null
            }
        }
    } catch (_: IllegalArgumentException) {
        null
    }

    /**
     * Whether [text] starts as what is copied here does, whatever became of the rest of it.
     */
    private fun isCopied(text: String) = text.take(START_LENGTH).filterNot { it.isWhitespace() }.startsWith("{\"$KIND\":")

    /**
     * Whether [text] nests deeper than [MAXIMUM_DEPTH], which reading it would run out of stack for.
     */
    private fun isTooDeep(text: String): Boolean {
        var depth = 0
        var isInString = false
        var isEscaped = false
        for (character in text) {
            when {
                isEscaped -> isEscaped = false
                isInString -> when (character) {
                    '\\' -> isEscaped = true
                    '"' -> isInString = false
                }
                character == '"' -> isInString = true
                character == '{' || character == '[' -> if (++depth > MAXIMUM_DEPTH) return true
                character == '}' || character == ']' -> depth--
            }
        }
        return false
    }

    private fun textOf(kind: String, content: JsonObject) = DefinitionJson.encode(
        JsonObject.serializer(),
        JsonObject(mapOf(KIND to JsonPrimitive(kind), VERSION to JsonPrimitive(ProjectFormat.CURRENT_VERSION)) + content),
    )
}
