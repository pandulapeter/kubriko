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

import com.pandulapeter.kubrikoCreator.schema.fieldsTogether
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PolymorphicKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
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
 * [value], unless there is a [problem] with it: it would put together what nobody meant.
 */
internal data class Merged<T>(val value: T, val problem: CommandProblem? = null)

/**
 * [now] with what [changed] made different of the value [shown], which may have been changed since by someone else: every other
 * field stays as it is now, and so does every other item of a list. What was changed on both sides is as [changed] has it. The
 * problem is [CommandProblem.CHANGED_BESIDE] when one side changed a field that means nothing without one the other did
 * ([fieldsTogether]), and [CommandProblem.CHANGED_MEANWHILE] when what was changed isn't there any longer: [now] is of another
 * kind than the value shown, or the items of a list can't be told apart.
 */
internal fun <T : Any> withChangesOf(serializer: KSerializer<T>, shown: T, changed: T, now: T): Merged<T> {
    if (changed == shown) return Merged(now)
    if (now == shown || now == changed) return Merged(changed)
    if (now::class != shown::class) return Merged(changed, CommandProblem.CHANGED_MEANWHILE)
    fun json(value: T) = WITH_DEFAULTS.encodeToJsonElement(serializer, value)
    val merge = ChangeMerge()
    val merged = merge.valueOf(serializer.descriptor, json(shown), json(changed), json(now))
    return Merged(WITH_DEFAULTS.decodeFromJsonElement(serializer, checkNotNull(merged)), merge.problem)
}

/**
 * Merges the JSON of three values as [withChangesOf] says, where null is a field left out. The descriptor of each says which fields
 * belong together, and is null where there is none to say it.
 */
@OptIn(ExperimentalSerializationApi::class)
private class ChangeMerge {
    var problem: CommandProblem? = null
        private set

    fun valueOf(descriptor: SerialDescriptor?, shown: JsonElement?, changed: JsonElement?, now: JsonElement?): JsonElement? = when {
        changed == shown -> now
        now == shown || now == changed -> changed
        shown is JsonObject && changed is JsonObject && now is JsonObject && shown[KIND] == changed[KIND] && shown[KIND] == now[KIND] ->
            mergedObject(descriptor?.ofKind(shown[KIND]), shown, changed, now)
        shown is JsonArray && changed is JsonArray && now is JsonArray -> mergedList(descriptor?.takeIf { it.kind == StructureKind.LIST }?.getElementDescriptor(0), shown, changed, now)
        else -> changed
    }

    private fun mergedObject(descriptor: SerialDescriptor?, shown: JsonObject, changed: JsonObject, now: JsonObject): JsonObject {
        val isMixed = descriptor?.fieldsTogether.orEmpty().any { group ->
            group.any { changed[it] != shown[it] && changed[it] != now[it] } && group.any { changed[it] == shown[it] && now[it] != shown[it] }
        }
        if (isMixed) problem = CommandProblem.CHANGED_BESIDE
        return JsonObject((now.keys + changed.keys).mapNotNull { key -> valueOf(descriptor?.fieldOf(key), shown[key], changed[key], now[key])?.let { key to it } }.toMap())
    }

    /**
     * The arguments of a call are told apart by the parameters they are for, and the items of any other list by where they are.
     */
    private fun mergedList(item: SerialDescriptor?, shown: JsonArray, changed: JsonArray, now: JsonArray): JsonElement {
        val byParameter = listOf(shown, changed, now).map { it.byParameter() ?: return mergedItems(item, shown, changed, now) }
        val (before, wanted, current) = byParameter
        if (before.keys.any { it !in current && it in wanted && wanted[it] != before[it] }) problem = CommandProblem.CHANGED_MEANWHILE
        return JsonArray((current.keys + wanted.keys).mapNotNull { valueOf(item, before[it], wanted[it], current[it]) })
    }

    /**
     * Nobody can tell which item is which once there are more or fewer, or one of them is somewhere else.
     */
    private fun mergedItems(item: SerialDescriptor?, shown: JsonArray, changed: JsonArray, now: JsonArray): JsonElement {
        val isInPlace = shown.size == now.size && now.indices.none { now[it] != shown[it] && now[it] in shown }
        if (isInPlace && shown.size == changed.size) return JsonArray(shown.indices.mapNotNull { valueOf(item, shown[it], changed[it], now[it]) })
        problem = CommandProblem.CHANGED_MEANWHILE
        return changed
    }

    private fun JsonArray.byParameter(): Map<JsonElement, JsonElement>? =
        associateBy { ((it as? JsonObject)?.get(PARAMETER)) ?: return null }.takeIf { it.size == size }

    private fun SerialDescriptor.ofKind(kind: JsonElement?): SerialDescriptor? = when (this.kind) {
        is PolymorphicKind -> (kind as? JsonPrimitive)?.let { getElementDescriptor(1).fieldOf(it.content) }
        StructureKind.CLASS -> this
        else -> null
    }

    private fun SerialDescriptor.fieldOf(name: String): SerialDescriptor? = getElementIndex(name).takeIf { it >= 0 }?.let(::getElementDescriptor)

    private companion object {
        const val PARAMETER = "parameter"
    }
}

/**
 * Writes what is as it is unless said otherwise too, or a list both sides added to couldn't be told from none.
 */
private val WITH_DEFAULTS = Json { encodeDefaults = true }

/**
 * The field that says which kind of value a JSON object is.
 */
private const val KIND = "type"
