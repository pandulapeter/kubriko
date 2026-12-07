/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * The local values of an Event ([EventDefinition.locals]): temporary numbers, texts, and toggles for calculations that
 * don't belong in a Property, generated as locals that start over each time the Event runs, or, in a routine or a custom
 * Block that takes time, each time it starts, keeping what its Blocks set them to across the frames it runs over.
 */
public object LocalValues {

    /**
     * The kinds a local value can be.
     */
    public val KINDS: List<PropertyKind> = listOf(PropertyKind.NUMBER, PropertyKind.TEXT, PropertyKind.TOGGLE)
}

/**
 * [this] type with [local] added to the local values of its Event at [eventIndex], at [index] (the end, when out of range).
 */
public fun BlockTypeDefinition.withLocalValueInserted(eventIndex: Int, index: Int, local: PropertyDefinition): BlockTypeDefinition =
    withEvent(eventIndex) { event -> event.copy(locals = event.locals.toMutableList().apply { add(index.coerceIn(0, size), local) }) }

/**
 * [this] type with the local value [name] of its Event at [eventIndex] replaced by [replacement], renamed with its Blocks
 * and Kotlin following when [replacement] has another name.
 */
public fun BlockTypeDefinition.withLocalValueReplaced(eventIndex: Int, name: String, replacement: PropertyDefinition): BlockTypeDefinition = withEvent(eventIndex) { event ->
    val replaced = event.copy(locals = event.locals.map { if (it.name == name) replacement else it })
    if (replacement.name == name) replaced else replaced.withOwnValueRenamed(name, replacement.name)
}

/**
 * [this] type without the local value [name] of its Event at [eventIndex] ([withOwnValueRemoved]).
 */
public fun BlockTypeDefinition.withLocalValueRemoved(eventIndex: Int, name: String): BlockTypeDefinition = withEvent(eventIndex) { event ->
    val removed = event.locals.firstOrNull { it.name == name } ?: return@withEvent event
    event.copy(locals = event.locals - removed).withOwnValueRemoved(removed)
}
