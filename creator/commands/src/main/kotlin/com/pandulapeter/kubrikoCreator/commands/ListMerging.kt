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

import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.scenes.ActorValueChanges
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.floatOrNull

/**
 * The [Applied.mergePart] of changing the starting value of [previous] to that of [changed]: null unless they are lists.
 */
internal fun mergePartOf(previous: PropertyDefinition, changed: PropertyDefinition): Any? = changed.items?.let { mergePartOf(previous.items, it) }

/**
 * The [Applied.mergePart] of giving [values] in place of those [saved] by name, or of what [properties] start with where
 * none is: null unless a list is among them.
 */
internal fun mergePartOf(values: List<ActorValueChanges.PropertyValue>, saved: Map<String, JsonElement>, properties: List<PropertyDefinition>): Any? =
    values.mapNotNull { value ->
        (value.numberList ?: value.textList)?.let { items -> mergePartOf(saved[value.name]?.items ?: properties.firstOrNull { it.name == value.name }?.items, items) }
    }.ifEmpty { null }

/**
 * The index of the one item that differs, or, as adding or removing items is a step of its own, what equals nothing else.
 */
private fun mergePartOf(previous: List<Any?>?, items: List<Any?>): Any =
    (if (previous?.size == items.size) items.indices.singleOrNull { items[it] != previous[it] } else null) ?: Any()

private val PropertyDefinition.items: List<Any>?
    get() = when (this) {
        is PropertyDefinition.NumberList -> initialValue
        is PropertyDefinition.TextList -> initialValue
        else -> null
    }

private val JsonElement.items: List<Any?>?
    get() = (this as? JsonArray)?.map { item -> (item as? JsonPrimitive)?.let { if (it.isString) it.content else it.floatOrNull } }
