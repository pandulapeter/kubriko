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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.RoutinePlacement

/**
 * A tab of the Block palette: one of its own categories, or one of the project's own that custom Blocks name.
 */
internal sealed interface PaletteTab {

    /**
     * What tells the tab apart across recompositions and Events, as a string so it can be saved.
     */
    val key: String

    data class BuiltIn(val category: BlockCategory) : PaletteTab {
        override val key: String get() = category.name
    }

    data class Own(val name: String) : PaletteTab {
        override val key: String get() = "$OWN_PREFIX$name"
    }

    companion object {
        private const val OWN_PREFIX = "own:"

        /**
         * The tabs an Event of [eventType] of a type of [typeKind] shows: each category with a Block for it or a custom
         * Block of [customBlocks] in it, and after the Custom Blocks one, those of the project's own, by name; the Timers
         * one only where Blocks [takesTimers], and those with nothing but Blocks about the other Actor only if a place in the Event [hasOther].
         */
        fun availableIn(eventType: EventType, typeKind: BlockTypeKind, customBlocks: List<CallableCustomBlock>, takesTimers: Boolean = true, hasOther: Boolean = false): List<PaletteTab> {
            val available = BlockCategory.availableIn(eventType, typeKind, hasOther).toSet()
            val withCustomBlocks = customBlocks.mapNotNullTo(HashSet()) { it.signature.paletteCategory?.let(BlockCategory::of) }
            val own = customBlocks.mapNotNull { it.ownCategory }.distinct().sortedWith(String.CASE_INSENSITIVE_ORDER).map(::Own)
            return BlockCategory.entries.filter { (it in available || it in withCustomBlocks) && (takesTimers || it != BlockCategory.TIMERS) }.flatMap { category ->
                if (category == BlockCategory.CUSTOM) listOf(BuiltIn(category)) + own else listOf(BuiltIn(category))
            }
        }
    }
}

/**
 * The category of the project's own this custom Block is in, or null for one of the palette's.
 */
internal val CallableCustomBlock.ownCategory: String? get() = signature.category.takeIf { signature.paletteCategory == null }

/**
 * What [tab] offers in an Event of [eventType] of a type of [typeKind]: a new Block of each kind it has there (a Result
 * Block only for a custom Block with its [result], those about the other Actor only if a place in the Event [hasOther], and
 * those that take time only where something [canWait] for them),
 * then a call of each of [customBlocks] in it; the Custom Blocks tab
 * lists a call of every custom Block, wherever it is, since a call is only ever made of one.
 */
internal fun paletteEntriesOf(
    tab: PaletteTab,
    eventType: EventType,
    typeKind: BlockTypeKind,
    customBlocks: List<CallableCustomBlock>,
    result: CustomBlockResult? = null,
    hasOther: Boolean = false,
    canWait: Boolean = true,
): List<BlockDefinition> = when (tab) {
    is PaletteTab.BuiltIn -> {
        val kinds = tab.category.kinds.filter { it != BlockKind.CALL_BLOCK && it.isAvailableIn(eventType, typeKind, hasOther) && it.givesResultOf(result) && (canWait || it.routines != RoutinePlacement.ONLY_IN_ROUTINES) }
        val calls = if (tab.category == BlockCategory.CUSTOM) customBlocks else customBlocks.filter { it.signature.paletteCategory == tab.category.id }
        kinds.map { it.createDefaultIn(typeKind) } + calls.map(CallableCustomBlock::toCall)
    }
    is PaletteTab.Own -> customBlocks.filter { it.ownCategory == tab.name }.map(CallableCustomBlock::toCall)
}

/**
 * Whether a Block of this kind belongs in a custom Block with [result]: a Result Block only where it is of its kind.
 */
private fun BlockKind.givesResultOf(result: CustomBlockResult?) = when (this) {
    BlockKind.RESULT_NUMBER -> result == CustomBlockResult.NUMBER
    BlockKind.RESULT_TEXT -> result == CustomBlockResult.TEXT
    BlockKind.RESULT_TOGGLE -> result == CustomBlockResult.TOGGLE
    else -> true
}
