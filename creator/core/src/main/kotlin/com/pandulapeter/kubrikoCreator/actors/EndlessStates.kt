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
 * Finds the states of the Actor types of [family] that surely switch to each other as they start, which never ends: each
 * has a started Event switching to the next outside every section, and nothing in those Events may end it. What depends on
 * a condition, on another Actor, or on code or Events elsewhere isn't one of them.
 */
public class EndlessStates(private val family: ActorTypeFamily) {

    /**
     * The states of [typeName] going around, the first one again as the last, each round once and without those its parent
     * has too, or an empty list.
     */
    public fun of(typeName: String): List<List<String>> = roundsOf(typeName) - family.parentOf(typeName)?.let(::roundsOf).orEmpty().toSet()

    private fun roundsOf(typeName: String): List<List<String>> {
        val states = family.statesOf(typeName)
        val next = states.associateWith { nextOf(typeName, it) }
        val found = HashSet<String>()
        return states.mapNotNull { first ->
            val passed = generateSequence(next[first]) { next[it] }.take(states.size).toList()
            val length = passed.indexOf(first) + 1
            if (length == 0 || !found.add(first)) return@mapNotNull null
            found += passed.take(length)
            listOf(first) + passed.take(length)
        }
    }

    /**
     * The state [state] surely switches to as it starts, or null.
     */
    private fun nextOf(typeName: String, state: String): String? {
        val blocks = blocksOf(typeName, EventType.STATE_STARTED, state)
        val endingBlocks = blocksOf(typeName, EventType.STATE_ENDED, state)
        if ((blocks + endingBlocks).any(::mayEndIt) || endingBlocks.any { it is BlockDefinition.SwitchState }) return null
        val sections = blocks.indices.filter { blocks[it].opensSection }.map { BlockNesting.sectionOf(blocks, it) }
        val switches = blocks.indices.filter { blocks[it] is BlockDefinition.SwitchState }
        if (switches.any { index -> sections.any { index in it } }) return null
        // One to the state it is in does nothing.
        val next = switches.map { (blocks[it] as BlockDefinition.SwitchState).state }.distinct().singleOrNull { it != state }
        return next?.takeIf { it in family.statesOf(typeName) && it !in family.carriedActorsOf(typeName) }
    }

    /**
     * The Blocks the Event of [type] about [state] runs in the Actors of [typeName], its parent's in place of Run the
     * parent's Event.
     */
    private fun blocksOf(typeName: String, type: EventType, state: String): List<BlockDefinition> {
        val blocks = family.definitionOf(typeName)?.events?.filter { it.type == type && it.trigger.state == state }?.takeIf { it.isNotEmpty() }?.flatMap { it.blocks }
        val ofParent by lazy { family.parentOf(typeName)?.let { blocksOf(it, type, state) }.orEmpty() }
        return blocks?.flatMap { if (it == BlockDefinition.RunParentEvent) ofParent else listOf(it) } ?: ofParent
    }

    private fun mayEndIt(block: BlockDefinition) = when (block) {
        BlockDefinition.RemoveSelf, BlockDefinition.RestartScene, is BlockDefinition.GoToScene, SavingBlock.LoadGame, is SavingBlock.StartNewGame, is BlockDefinition.SendEvent, is BlockDefinition.Kotlin -> true
        else -> block.customBlockCalls.isNotEmpty()
    }
}
