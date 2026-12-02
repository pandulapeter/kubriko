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
 * What sends what among the custom Events of [types]: a custom Event leads to every one the Events receiving it send at
 * once, in their own Blocks or in the custom Blocks they run (through [calls]). A Send that waits for the next frame (from
 * an Actor's added Event) leads nowhere, since it can't run its receivers again within the frame. A custom Event that
 * leads back to itself would run its receivers forever, so the commands refuse what would make one ([wouldLoop]).
 */
public class CustomEventGraph(
    private val types: List<BlockTypeDefinition>,
    private val calls: CustomBlockCalls,
) {
    private val customBlockSends: Map<CustomBlockCalls.Key, Set<String>> by lazy {
        buildMap<CustomBlockCalls.Key, MutableSet<String>> {
            types.forEach { type ->
                type.customBlocks.forEach { event ->
                    getOrPut(calls.keyOf(type.name, checkNotNull(event.name)), ::HashSet).addAll(directSendsOf(event.blocks))
                }
            }
        }
    }

    private val receiversCalls: Map<String, Set<CustomBlockCalls.Key>> by lazy {
        buildMap<String, MutableSet<CustomBlockCalls.Key>> {
            types.forEach { type ->
                type.events.filter { it.type.isCustomEvent }.forEach { event ->
                    event.customEvent?.let { name -> getOrPut(name, ::HashSet).addAll(calledBy(type.name, event.blocks)) }
                }
            }
        }
    }

    private val offTheFrameCalls: Set<CustomBlockCalls.Key> by lazy {
        types.flatMapTo(HashSet()) { type -> type.events.filter { CustomEvents.isSentNextFrame(it.type, type.kind) }.flatMap { calledBy(type.name, it.blocks) } }
    }

    private val sends: Map<String, Set<String>> by lazy {
        buildMap<String, MutableSet<String>> {
            types.forEach { type ->
                type.events.filter { it.type.isCustomEvent }.forEach { event ->
                    event.customEvent?.let { name -> getOrPut(name, ::HashSet).addAll(sendsOf(type.name, event.blocks)) }
                }
            }
        }
    }

    /**
     * The custom Events [blocks] of the type [typeName] send at once, themselves or through the custom Blocks they run.
     */
    public fun sendsOf(typeName: String, blocks: List<BlockDefinition>): Set<String> =
        directSendsOf(blocks) + calledBy(typeName, blocks).flatMap(calls::reachedFrom).flatMap { customBlockSends[it].orEmpty() }

    /**
     * The custom Events the custom Block [key] sends at once, itself or through the custom Blocks it runs.
     */
    public fun sendsOf(key: CustomBlockCalls.Key): Set<String> = calls.reachedFrom(key).flatMapTo(HashSet()) { customBlockSends[it].orEmpty() }

    /**
     * Whether sending [from] runs the receivers of [to], at once or through what they send: [to] is among what [from]'s
     * receivers send, or what those lead to.
     */
    public fun leadsTo(from: String, to: String): Boolean {
        val visited = HashSet<String>()
        val pending = ArrayDeque(sends[from].orEmpty())
        while (pending.isNotEmpty()) {
            val name = pending.removeFirst()
            if (name == to) return true
            if (visited.add(name)) pending.addAll(sends[name].orEmpty())
        }
        return false
    }

    /**
     * The custom Events whose receivers run the custom Block [key], directly or through other custom Blocks.
     */
    public fun receivedRunning(key: CustomBlockCalls.Key): Set<String> = receiversCalls.filterValues { called -> called.any { calls.reaches(it, key) } }.keys

    /**
     * Whether an Event running off the game's frame (an Actor's added Event, [CustomEvents.isSentNextFrame]) runs the
     * custom Block [key], directly or through other custom Blocks, so a Send in it would run its receivers on that thread.
     */
    public fun isRunOffTheFrame(key: CustomBlockCalls.Key): Boolean = offTheFrameCalls.any { calls.reaches(it, key) }

    /**
     * Whether Blocks running while the custom Events [running] are received would make one of them lead back to itself by
     * sending [sent] at once: [sent] is one of them, or leads to one.
     */
    public fun wouldLoop(running: Collection<String>, sent: Collection<String>): Boolean = sent.any { name -> name in running || running.any { leadsTo(name, it) } }

    /**
     * A custom Event that leads back to itself, if any, which only a change outside the Blocks' validation (a file edited by
     * hand) can make.
     */
    public fun firstLoop(): String? = sends.keys.sorted().firstOrNull { leadsTo(it, it) }

    private fun calledBy(typeName: String, blocks: List<BlockDefinition>) = blocks.flatMap { block -> block.customBlockCalls.mapNotNull { calls.calledBy(typeName, it) } }

    private fun directSendsOf(blocks: List<BlockDefinition>) = blocks.mapNotNullTo(HashSet()) { block -> (block as? BlockDefinition.SendEvent)?.event?.ifEmpty { null } }
}
