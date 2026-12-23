/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * The [Applied.mergePart] of changing [previous] to [changed], two values [serializer] writes as JSON objects: the names
 * of the fields that differ, so that typing into one field merges, and then changing another doesn't.
 */
internal fun <T> changedFieldsOf(serializer: KSerializer<T>, previous: T, changed: T): Set<String> {
    val before = Json.encodeToJsonElement(serializer, previous).jsonObject
    val after = Json.encodeToJsonElement(serializer, changed).jsonObject
    return (before.keys + after.keys).filterTo(HashSet()) { before[it] != after[it] }
}

/**
 * [now] with what [changed] made different of the value [shown], which may have been changed since by someone else: every other
 * field stays as it is now. What was changed on both sides is as [changed] has it. Null when [now] is of another kind than the
 * value shown was, so that the change means nothing there.
 */
internal fun <T : Any> withChangesOf(serializer: KSerializer<T>, shown: T, changed: T, now: T): T? = when {
    now == shown || now == changed -> changed
    now::class != shown::class -> null
    else -> {
        fun json(value: T) = Json.encodeToJsonElement(serializer, value)
        Json.decodeFromJsonElement(serializer, checkNotNull(withChangesOf(json(shown), json(changed), json(now))))
    }
}

/**
 * The same for the JSON of the three, where null is a field left out. An object of one kind in all of them is changed field by
 * field, and anything else, a list too, as a whole.
 */
private fun withChangesOf(shown: JsonElement?, changed: JsonElement?, now: JsonElement?): JsonElement? = when {
    changed == shown -> now
    now == shown -> changed
    shown is JsonObject && changed is JsonObject && now is JsonObject && shown[KIND] == changed[KIND] && shown[KIND] == now[KIND] ->
        JsonObject((now.keys + changed.keys).mapNotNull { key -> withChangesOf(shown[key], changed[key], now[key])?.let { key to it } }.toMap())
    else -> changed
}

/**
 * What [changed] says that the value [shown] didn't, as text, or null for nothing: what was typed to change it.
 */
public fun <T : Any> changedTextOf(serializer: KSerializer<T>, shown: T, changed: T): String? = buildList {
    addChangedTexts(Json.encodeToJsonElement(serializer, shown), Json.encodeToJsonElement(serializer, changed))
}.joinToString("\n").ifEmpty { null }

private fun MutableList<String>.addChangedTexts(shown: JsonElement?, changed: JsonElement) {
    if (changed == shown) return
    when (changed) {
        is JsonObject -> changed.forEach { (key, value) -> if (key != KIND) addChangedTexts((shown as? JsonObject)?.get(key), value) }
        is JsonArray -> changed.forEachIndexed { index, value -> addChangedTexts((shown as? JsonArray)?.getOrNull(index), value) }
        is JsonPrimitive -> if (changed.content.isNotBlank()) add(changed.content)
    }
}

/**
 * The field that says which kind of value a JSON object is.
 */
private const val KIND = "type"
