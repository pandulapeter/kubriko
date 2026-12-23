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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * How the type definitions are written to their files: what fits on a line stays on one, so that each Block is a line of
 * its own, which is short for the AI to read and edit, and a line of its own in a git diff.
 */
internal object DefinitionJson {
    private const val LINE_LENGTH = 160
    private const val INDENT = "  "

    val json = Json {
        encodeDefaults = true
        explicitNulls = false
        ignoreUnknownKeys = true
    }

    fun <T> decode(serializer: KSerializer<T>, text: String): T = json.decodeFromString(serializer, text)

    fun encode(definition: BlockTypeDefinition): String = when (definition) {
        is ActorTypeDefinition -> encode(ActorTypeDefinition.serializer(), definition)
        is ManagerTypeDefinition -> encode(ManagerTypeDefinition.serializer(), definition)
    }

    /**
     * [value] as the text of its file, ending in a line break.
     */
    fun <T> encode(serializer: KSerializer<T>, value: T): String = buildString {
        appendElement(json.encodeToJsonElement(serializer, value), indent = "")
        append('\n')
    }

    private fun StringBuilder.appendElement(element: JsonElement, indent: String) {
        val line = element.onOneLine()
        when {
            indent.length + line.length <= LINE_LENGTH -> append(line)
            element is JsonObject -> appendEntries(element.entries, indent, '{', '}') { (key, value), inner ->
                append(JsonPrimitive(key)).append(": ")
                appendElement(value, inner)
            }
            element is JsonArray -> appendEntries(element, indent, '[', ']') { value, inner -> appendElement(value, inner) }
            else -> append(line)
        }
    }

    private fun <T> StringBuilder.appendEntries(entries: Collection<T>, indent: String, open: Char, close: Char, appendEntry: StringBuilder.(T, String) -> Unit) {
        val inner = indent + INDENT
        append(open).append('\n')
        entries.forEachIndexed { index, entry ->
            append(inner)
            appendEntry(entry, inner)
            if (index < entries.size - 1) append(',')
            append('\n')
        }
        append(indent).append(close)
    }

    private fun JsonElement.onOneLine(): String = when (this) {
        is JsonObject -> entries.joinToString(", ", "{", "}") { (key, value) -> "${JsonPrimitive(key)}: ${value.onOneLine()}" }
        is JsonArray -> joinToString(", ", "[", "]") { it.onOneLine() }
        is JsonPrimitive -> toString()
    }
}
