/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ListedRule
import com.pandulapeter.kubrikoCreator.actors.RuleList

/**
 * Where a rule goes: before, or ([isAfter]) after, the rule whose Block is at [targetBlockIndex] of the Event at
 * [targetEventIndex] (`move_rule`).
 */
internal data class RuleDrop(
    val targetEventIndex: Int,
    val targetBlockIndex: Int,
    val isAfter: Boolean,
)

/**
 * Where each of [rules] (every listed rule of [definition], in order) can be dropped, each answer worked out once, since a
 * drag asks on every frame.
 */
internal class RuleDrops(
    private val rules: List<ListedRule>,
    private val definition: ActorTypeDefinition,
) {
    private val known = HashMap<Long, RuleDrop?>()

    /**
     * Where the rule at [draggedIndex] goes when dropped into [gap] (0 is before the first): before the rule after the
     * gap, or else after the one before it. Null where it would stay where it is or can't go without changing what it
     * checks ([RuleList.moved]).
     */
    fun of(draggedIndex: Int, gap: Int): RuleDrop? = known.getOrPut(draggedIndex.toLong() shl 32 or gap.toLong()) {
        val dragged = rules.getOrNull(draggedIndex)
        if (dragged == null || gap == draggedIndex || gap == draggedIndex + 1) {
            null
        } else {
            fun RuleDrop.isAllowed() =
                RuleList.moved(definition, rules, dragged.eventIndex, dragged.blockIndex, targetEventIndex, targetBlockIndex, isAfter) is RuleList.Move.Moved
            val before = rules.getOrNull(gap)?.let { RuleDrop(it.eventIndex, it.blockIndex, isAfter = false) }
            val after = rules.getOrNull(gap - 1)?.let { RuleDrop(it.eventIndex, it.blockIndex, isAfter = true) }
            before?.takeIf { it.isAllowed() } ?: after?.takeIf { it.isAllowed() }
        }
    }

    /**
     * The nearest places above and below the rule at [index] it can go, which may be past a section holding several rules.
     * Asks about every gap between, so only for a menu that is open.
     */
    fun nearestOf(index: Int) = NearestRuleDrops(
        up = (index - 1 downTo 0).firstNotNullOfOrNull { of(index, it) },
        down = (index + 2..rules.size).firstNotNullOfOrNull { of(index, it) },
    )
}

/**
 * Where a rule's Move up and Move down put it, each null when there is no such place.
 */
internal class NearestRuleDrops(val up: RuleDrop?, val down: RuleDrop?)
