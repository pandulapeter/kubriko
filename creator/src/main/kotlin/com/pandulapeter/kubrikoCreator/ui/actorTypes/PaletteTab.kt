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

    /**
     * The user's own Blocks, which every project of theirs shares.
     */
    data object MyBlocks : PaletteTab {
        override val key: String get() = "my"
    }

    companion object {
        private const val OWN_PREFIX = "own:"

        /**
         * The tabs an Event of [eventType] of a type of [typeKind] shows: each category with a Block for it or a custom
         * Block of [customBlocks] in it, and after the Custom Blocks one, those of the project's own, by name; the Timers
         * one only where Blocks [takesTimers], the user's own Blocks last if there are any ([hasMyBlocks]), and those with nothing but Blocks about the other Actor only if a place in the Event [hasOther].
         */
        fun availableIn(eventType: EventType, typeKind: BlockTypeKind, customBlocks: List<CallableCustomBlock>, takesTimers: Boolean = true, hasOther: Boolean = false, hasMyBlocks: Boolean = false): List<PaletteTab> {
            val available = BlockCategory.availableIn(eventType, typeKind, hasOther).toSet()
            val ofProject = customBlocks.filterNot { it.isMyBlock }
            val withCustomBlocks = ofProject.mapNotNullTo(HashSet()) { it.signature.paletteCategory?.let(BlockCategory::of) }
            val own = ofProject.mapNotNull { it.ownCategory }.distinct().sortedWith(String.CASE_INSENSITIVE_ORDER).map(::Own)
            return BlockCategory.entries.filter { (it in available || it in withCustomBlocks) && (takesTimers || it != BlockCategory.TIMERS) }.flatMap { category ->
                if (category == BlockCategory.CUSTOM) listOf(BuiltIn(category)) + own else listOf(BuiltIn(category))
            } + listOfNotNull(MyBlocks.takeIf { hasMyBlocks })
        }
    }
}

/**
 * The category of the project's own this custom Block is in, or null for one of the palette's.
 */
internal val CallableCustomBlock.ownCategory: String? get() = signature.category.takeIf { signature.paletteCategory == null }

/**
 * The tab this custom Block is in, besides the Custom Blocks one, which lists every one.
 */
internal val CallableCustomBlock.tab: PaletteTab
    get() = if (isMyBlock) PaletteTab.MyBlocks else ownCategory?.let(PaletteTab::Own) ?: PaletteTab.BuiltIn(signature.paletteCategory?.let(BlockCategory::of) ?: BlockCategory.CUSTOM)

/**
 * The two letters each of [tabs] is known by: the initials of a name of several words, otherwise its first two, and the
 * first letter with the next one that tells it apart where another tab before it has the same.
 */
internal fun ownTabFaces(tabs: List<PaletteTab.Own>): Map<PaletteTab.Own, String> {
    val taken = HashSet<String>()
    return tabs.associateWith { tab ->
        val words = tab.name.split(' ', '-', '_').filter { it.isNotEmpty() }
        val letters = words.joinToString("")
        val first = letters.take(1).uppercase()
        val seconds = listOfNotNull(words.getOrNull(1)?.first()?.uppercaseChar()) + letters.drop(1).toList()
        (seconds.map { "$first$it" }.firstOrNull { it !in taken } ?: (first + seconds.firstOrNull().let { it ?: "" })).also { taken += it }
    }
}

/**
 * What [tab] offers in an Event of [eventType] of a type of [typeKind]: a new Block of each kind it has there (a Result
 * Block only for a custom Block with its [result], those about the other Actor only if a place in the Event [hasOther], and
 * those that take time only where something [canWait] for them),
 * then a call of each of [customBlocks] in it; the Custom Blocks tab
 * lists a call of every custom Block, wherever it is, since a call is only ever made of one. What a beat waits with is offered in
 * its Story tab too, since a beat is over once its Blocks have run.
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
    PaletteTab.MyBlocks -> customBlocks.filter { it.isMyBlock }.map(CallableCustomBlock::toCall)
    is PaletteTab.BuiltIn -> {
        val ofProject = customBlocks.filterNot { it.isMyBlock }
        val isStoryOfBeat = eventType == EventType.BEAT && tab.category == BlockCategory.STORY
        val kinds = (if (isStoryOfBeat) KINDS_A_BEAT_LASTS_BY else emptyList()).plus(tab.category.kinds).filter { it != BlockKind.CALL_BLOCK && it.isOfferedIn(eventType, typeKind, result, hasOther, canWait) }
        val calls = if (tab.category == BlockCategory.CUSTOM) ofProject else ofProject.filter { it.signature.paletteCategory == tab.category.id }
        kinds.map { it.createDefaultIn(typeKind) } + calls.map(CallableCustomBlock::toCall)
    }
    is PaletteTab.Own -> customBlocks.filter { !it.isMyBlock && it.ownCategory == tab.name }.map(CallableCustomBlock::toCall)
}

/**
 * Whether the palette offers a Block of this kind in an Event of [eventType] of a type of [typeKind], as [paletteEntriesOf]
 * describes.
 */
internal fun BlockKind.isOfferedIn(eventType: EventType, typeKind: BlockTypeKind, result: CustomBlockResult?, hasOther: Boolean, canWait: Boolean) =
    isAvailableIn(eventType, typeKind, hasOther) && (eventType != EventType.CONVERSATION || this !in KINDS_OF_A_TYPE) && (givenResult == null || givenResult == result) && (canWait || routines != RoutinePlacement.ONLY_IN_ROUTINES)

/**
 * The result a Block of this kind works out, which only a custom Block with that result can have, or null for any other Block.
 */
internal val BlockKind.givenResult
    get() = when (this) {
        BlockKind.RESULT_NUMBER -> CustomBlockResult.NUMBER
        BlockKind.RESULT_TEXT -> CustomBlockResult.TEXT
        BlockKind.RESULT_TOGGLE -> CustomBlockResult.TOGGLE
        else -> null
    }

/**
 * The Blocks a beat most likely waits with for what it is about.
 */
private val KINDS_A_BEAT_LASTS_BY = listOf(BlockKind.WAIT_UNTIL, BlockKind.WAIT_FOR_EVENT)

/**
 * The Blocks about what a type has of its own (Timers, routines, and states), which a conversation, being of none, isn't offered.
 */
private val KINDS_OF_A_TYPE = setOf(BlockKind.START_TIMER, BlockKind.STOP_TIMER, BlockKind.START_ROUTINE, BlockKind.STOP_ROUTINE, BlockKind.SWITCH_STATE)
