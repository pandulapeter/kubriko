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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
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
 * Where the rule at [draggedIndex] of [rules] (every listed rule of [definition], in order) goes when dropped into [gap]
 * (0 is before the first): before the rule after the gap, or else after the one before it. Null where it would stay where
 * it is or can't go without changing what it checks ([RuleList.moved]).
 */
internal fun ruleDropOf(
    rules: List<ListedRule>,
    draggedIndex: Int,
    gap: Int,
    definition: ActorTypeDefinition,
    family: ActorTypeFamily?,
): RuleDrop? {
    val dragged = rules.getOrNull(draggedIndex) ?: return null
    if (gap == draggedIndex || gap == draggedIndex + 1) return null
    fun RuleDrop.isAllowed() = RuleList.moved(definition, family, dragged.eventIndex, dragged.blockIndex, targetEventIndex, targetBlockIndex, isAfter) is RuleList.Move.Moved
    val before = rules.getOrNull(gap)?.let { RuleDrop(it.eventIndex, it.blockIndex, isAfter = false) }
    val after = rules.getOrNull(gap - 1)?.let { RuleDrop(it.eventIndex, it.blockIndex, isAfter = true) }
    return before?.takeIf { it.isAllowed() } ?: after?.takeIf { it.isAllowed() }
}
