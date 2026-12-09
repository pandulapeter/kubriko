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
 * Which custom Blocks the Blocks of each custom Block of a project call, so that a call that would run a custom Block
 * again from inside itself (directly, or through others) is refused before a beginner meets a stack overflow; Repeat is
 * the loop. A custom Block is known by its owner ([customBlockOwnerOf]), so a child's replacing one counts as the same:
 * its parent's Blocks calling it may run the child's.
 */
public class CustomBlockCalls(
    private val types: List<BlockTypeDefinition>,
    private val family: ActorTypeFamily = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>()),
) {

    /**
     * A custom Block as calls reach it: its owner and its name.
     */
    public data class Key(
        val owner: String,
        val name: String,
    )

    private val typesByName: Map<String, BlockTypeDefinition> by lazy { types.reversed().associateBy { it.name } }

    private val calls: Map<Key, Set<Key>> by lazy {
        buildMap<Key, MutableSet<Key>> {
            types.forEach { type ->
                type.customBlocks.forEach { event ->
                    val source = keyOf(type.name, checkNotNull(event.name))
                    val targets = getOrPut(source, ::HashSet)
                    event.blocks.forEach { block -> block.customBlockCalls.forEach { call -> calledBy(type.name, call)?.let(targets::add) } }
                }
            }
        }
    }

    /**
     * The custom Block [name] as the Blocks of [typeName] reach it without naming a Manager type.
     */
    public fun keyOf(typeName: String, name: String): Key = Key(customBlockOwnerOf(typeName, name, family, typesByName::get), name)

    /**
     * The custom Block [call] calls from the type [typeName], if it names one.
     */
    public fun calledBy(typeName: String, call: CallsCustomBlock): Key? = call.block.ifEmpty { null }?.let { name ->
        call.manager?.let { Key(it, name) } ?: keyOf(typeName, name)
    }

    /**
     * A custom Block that can run itself again through what it calls, if any, which only a change outside the call
     * Blocks' validation (a new parent) can make.
     */
    public fun firstRecursive(): Key? = calls.entries.firstOrNull { (key, callees) -> callees.any { reaches(it, key) } }?.key

    /**
     * Every custom Block running [from] can run: itself, what it calls, and what those call.
     */
    public fun reachedFrom(from: Key): Set<Key> {
        val visited = HashSet<Key>()
        val pending = ArrayDeque(listOf(from))
        while (pending.isNotEmpty()) {
            val key = pending.removeFirst()
            if (visited.add(key)) pending.addAll(calls[key].orEmpty())
        }
        return visited
    }

    /**
     * Whether running [from] can run [to]: it is [to], or calls it, or calls what does.
     */
    public fun reaches(from: Key, to: Key): Boolean {
        val visited = HashSet<Key>()
        val pending = ArrayDeque(listOf(from))
        while (pending.isNotEmpty()) {
            val key = pending.removeFirst()
            if (key == to) return true
            if (visited.add(key)) pending.addAll(calls[key].orEmpty())
        }
        return false
    }
}
