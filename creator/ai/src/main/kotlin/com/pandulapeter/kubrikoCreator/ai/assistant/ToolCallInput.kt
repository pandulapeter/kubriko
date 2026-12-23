/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import com.agentclientprotocol.model.SessionUpdate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * What [this] call hands to its tool, as indented lines a user can read, or an empty string if the agent told nothing of
 * it. Texts in [shownElsewhere] are left out.
 */
internal fun SessionUpdate.ToolCallUpdate.readableInput(shownElsewhere: Set<String>): String {
    val input = rawInput ?: return ""
    return buildList { addLinesOf(input, name = "", indent = "", shownElsewhere) }.joinToString("\n")
}

private fun MutableList<String>.addLinesOf(value: JsonElement, name: String, indent: String, shownElsewhere: Set<String>) {
    val lead = indent + name
    when (value) {
        is JsonNull -> if (name.isNotEmpty()) add("${lead}null")
        is JsonPrimitive -> when {
            value.isString && value.content in shownElsewhere -> Unit
            '\n' in value.content -> {
                if (name.isNotEmpty()) add(lead.trimEnd())
                value.content.lines().forEach { add(indent + INDENT + it) }
            }
            else -> add(lead + if (value.isString && value.content.isBlank()) "\"${value.content}\"" else value.content)
        }
        is JsonObject -> addNested(name, lead) { value.forEach { (key, item) -> addLinesOf(item, "$key: ", if (name.isEmpty()) indent else indent + INDENT, shownElsewhere) } }
        is JsonArray -> addNested(name, lead) { value.forEach { addLinesOf(it, "- ", if (name.isEmpty()) indent else indent + INDENT, shownElsewhere) } }
    }
}

/**
 * Adds [items] under a line of their own that says their [name], if they have both.
 */
private fun MutableList<String>.addNested(name: String, lead: String, items: MutableList<String>.() -> Unit) {
    val nested = buildList(items)
    if (name.isNotEmpty() && nested.isNotEmpty()) add(lead.trimEnd())
    addAll(nested)
}

private const val INDENT = "  "
