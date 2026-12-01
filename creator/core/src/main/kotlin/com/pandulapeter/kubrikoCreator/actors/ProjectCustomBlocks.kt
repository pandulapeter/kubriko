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
 * The project's own custom Blocks, which any Actor type calls by name as if it declared them. Each is generated into every
 * Actor type that calls it ([mergedInto]), so its Blocks reach what that type's class has, and only what every Actor type
 * has is offered in them.
 */
public object ProjectCustomBlocks {

    /**
     * The folder under `.kubriko` that keeps them, one file each, named after it.
     */
    public const val FOLDER: String = "blocks"

    /**
     * [types] with each Actor type declaring the custom Blocks of [blocks] its Blocks call, directly or through others of
     * [blocks], unless it declares or inherits one of that name: a parent's copy serves its children, so a child calling
     * one too doesn't declare it again.
     */
    public fun mergedInto(types: List<BlockTypeDefinition>, blocks: List<EventDefinition>): List<BlockTypeDefinition> {
        val byName = blocks.filter { it.type.isCustomBlock && it.name != null }.associateBy { checkNotNull(it.name) }
        if (byName.isEmpty()) return types
        val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>())
        val merged = HashMap<String, Set<String>>()
        fun mergedNamesOf(type: ActorTypeDefinition): Set<String> = merged.getOrPut(type.name) {
            val inherited = family.ancestorsOf(type.name).flatMap { ancestor ->
                family.definitionOf(ancestor)?.let { definition -> definition.customBlocks.mapNotNull { it.name } + mergedNamesOf(definition) }.orEmpty()
            }
            val own = type.customBlocks.mapNotNullTo(HashSet()) { it.name }
            calledFrom(type.events, byName).filterTo(LinkedHashSet()) { it !in own && it !in inherited }
        }
        return types.map { type ->
            if (type !is ActorTypeDefinition) return@map type
            val names = mergedNamesOf(type)
            if (names.isEmpty()) type else type.copy(events = type.events + names.mapNotNull(byName::get))
        }
    }

    /**
     * The names among [blocks] that [events] call without naming a Manager type, and those they call in turn, in the order
     * they are first reached.
     */
    private fun calledFrom(events: List<EventDefinition>, blocks: Map<String, EventDefinition>): Set<String> {
        val reached = LinkedHashSet<String>()
        val pending = ArrayDeque(events.flatMap(::callsOf))
        while (pending.isNotEmpty()) {
            val name = pending.removeFirst()
            val block = blocks[name] ?: continue
            if (reached.add(name)) pending.addAll(callsOf(block))
        }
        return reached
    }

    private fun callsOf(event: EventDefinition) = event.blocks.flatMap { block -> block.customBlockCalls.filter { it.manager == null }.map { it.block } }
}
