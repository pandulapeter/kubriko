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
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Blocks and Events as the text they are on the system clipboard, so that they can go to another Event, type, or project: written as
 * the type files hold them ([DefinitionJson]), so that they can be pasted into one of those or into a chat with the AI too.
 */
public object BlockClipboard {
    private const val KIND = "kubrikoCreator"
    private const val BLOCKS = "blocks"
    private const val EVENT = "event"

    /**
     * The longest text that is read, since whatever is on the clipboard is parsed while the editor waits.
     */
    private const val MAXIMUM_LENGTH = 2_000_000

    private val blocksSerializer = ListSerializer(BlockDefinition.serializer())

    /**
     * What a text of the clipboard holds.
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
     * What [text] holds, or null when that isn't something copied in Kubriko Creator, or holds a Block this version of it
     * doesn't know.
     */
    public fun read(text: String): Content? {
        if (text.length > MAXIMUM_LENGTH || KIND !in text) return null
        return try {
            val content = DefinitionJson.json.parseToJsonElement(text) as? JsonObject ?: return null
            when ((content[KIND] as? JsonPrimitive)?.content) {
                BLOCKS -> content[BLOCKS]
                    ?.let { DefinitionJson.json.decodeFromJsonElement(blocksSerializer, it) }
                    ?.takeIf { it.isNotEmpty() }
                    ?.let(Content::Blocks)
                EVENT -> content[EVENT]?.let { DefinitionJson.json.decodeFromJsonElement(EventDefinition.serializer(), it) }?.let(Content::Event)
                else -> null
            }
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun textOf(kind: String, content: JsonObject) = DefinitionJson.encode(JsonObject.serializer(), JsonObject(mapOf(KIND to JsonPrimitive(kind)) + content))
}
