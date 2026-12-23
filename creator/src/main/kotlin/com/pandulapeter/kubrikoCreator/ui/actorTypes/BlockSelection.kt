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

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.ui.components.ListItemKeys
import kotlin.math.max
import kotlin.math.min

/**
 * The run of Blocks selected in the Event shown, from the one a selection began at to the one the keys are at, both kept
 * as their [ListItemKeys] keys, so that the run follows its Blocks through edits, and always closed over the sections it
 * reaches into ([closedRange]). A selected Block that someone else (the AI, an undo) removes leaves nothing selected
 * rather than its neighbor, which a key pressed at that moment would act on; [placeIn] remembers where it was.
 */
@Stable
internal class BlockSelection {
    private var anchor by mutableStateOf<Long?>(null)
    private var current by mutableStateOf<Long?>(null)
    private var place by mutableIntStateOf(0)
    private var keys: List<Long> = emptyList()
    private var nesting: List<BlockNesting> = emptyList()
    private var awaited: Awaited? = null

    /**
     * The Blocks the selection is in, as they were last shown ([follow]).
     */
    var blocks: List<BlockDefinition> = emptyList()
        private set

    /**
     * The Blocks selected, as indexes of [blocks], or null for none.
     */
    val range: IntRange? get() = rangeIn(keys, nesting)

    /**
     * What an Event holds once a change of it is made, and which of it is selected then.
     */
    private class Awaited(val blocks: List<BlockDefinition>, val selected: IntRange)

    /**
     * The Blocks selected among those with [keys] and [nesting], or null for none.
     */
    fun rangeIn(keys: List<Long>, nesting: List<BlockNesting>): IntRange? {
        val from = keys.indexOf(anchor ?: return null)
        val to = keys.indexOf(current ?: return null)
        return if (from < 0 || to < 0) null else nesting.closedRange(from, to)
    }

    /**
     * Where the keys are among the Blocks with [keys]: at the one they last went to, or, with nothing selected, where they
     * start from. Null without Blocks.
     */
    fun placeIn(keys: List<Long>): Int? = when {
        keys.isEmpty() -> null
        else -> keys.indexOf(current).takeIf { it >= 0 } ?: place.coerceIn(keys.indices)
    }

    /**
     * Takes the [blocks] shown now, with their [keys] and [nesting].
     *
     * @return Whether they are what [selectAfter] waited for, so that other Blocks are selected.
     */
    fun follow(blocks: List<BlockDefinition>, keys: List<Long>, nesting: List<BlockNesting>): Boolean {
        val isChanged = blocks != this.blocks
        this.blocks = blocks
        this.keys = keys
        this.nesting = nesting
        if (!isChanged) return false
        val awaited = awaited
        this.awaited = null
        if (awaited != null && awaited.blocks == blocks) {
            selectRange(awaited.selected)
            return true
        }
        val isAnchorThere = anchor in keys
        val isCurrentThere = current in keys
        when {
            isCurrentThere -> {
                if (!isAnchorThere) anchor = current
                place = keys.indexOf(current)
            }
            isAnchorThere -> select(checkNotNull(anchor))
            else -> clear()
        }
        return false
    }

    /**
     * Selects the Block of [key], with everything in the section it opens.
     */
    fun select(key: Long) {
        anchor = key
        current = key
        awaited = null
        placeIn(keys)?.let { place = it }
    }

    /**
     * Selects from where the selection began to the Block of [key].
     */
    fun extendTo(key: Long) {
        val start = anchor?.takeIf { it in keys } ?: key
        select(key)
        anchor = start
    }

    /**
     * Goes [by] Blocks down, or up when that is negative: the first time to where the keys are. While [isExtending], it goes
     * as far as it takes to select more, or less, than before, since a section is selected whole.
     *
     * @return Where the keys are now, or null without Blocks.
     */
    fun move(by: Int, isExtending: Boolean): Int? {
        val from = placeIn(keys) ?: return null
        if (current == null) return goTo(from, isExtending = false)
        val anchorIndex = keys.indexOf(anchor)
        if (!isExtending || anchorIndex < 0) return goTo((from + by).coerceIn(keys.indices), isExtending = false)
        val before = range
        val to = generateSequence(from + by) { it + by }.takeWhile { it in keys.indices }.firstOrNull { nesting.closedRange(anchorIndex, it) != before } ?: return from
        return goTo(to, isExtending = true)
    }

    /**
     * Goes to the first Block, or to the last one when [isToEnd], selecting all on the way there while [isExtending].
     *
     * @return Where the keys are now, or null without Blocks.
     */
    fun jump(isToEnd: Boolean, isExtending: Boolean): Int? = if (keys.isEmpty()) null else goTo(if (isToEnd) keys.lastIndex else 0, isExtending)

    private fun goTo(index: Int, isExtending: Boolean): Int {
        if (isExtending) extendTo(keys[index]) else select(keys[index])
        return index
    }

    fun selectAll() {
        if (keys.isNotEmpty()) selectRange(keys.indices)
    }

    fun clear() {
        anchor = null
        current = null
        awaited = null
    }

    /**
     * Selects the Blocks at [selected] once the Event holds [after], what a command just asked for makes of it: a change
     * someone else makes first settles that nothing is.
     */
    fun selectAfter(after: List<BlockDefinition>, selected: IntRange) {
        if (after == blocks) selectRange(selected) else awaited = Awaited(after, selected)
    }

    /**
     * Selects the Blocks at [range], with the keys at the last of them that isn't in a section of another.
     */
    private fun selectRange(range: IntRange) {
        val last = range.last
        if (range.isEmpty() || last !in keys.indices) return clear()
        val opener = if (nesting[last].role == BlockNesting.Role.CLOSES) range.lastOrNull { nesting[it].role == BlockNesting.Role.OPENS && nesting[it].depth == nesting[last].depth } else null
        select(keys[opener ?: last])
        anchor = keys[range.first]
    }
}

/**
 * The smallest run of whole Blocks from the one at [from] to the one at [to]: a section either end reaches into is in it
 * from the Block that opens it to its end. An else or end Block alone stays alone, so that it can be moved or removed.
 */
internal fun List<BlockNesting>.closedRange(from: Int, to: Int): IntRange {
    val first = min(from, to)
    val last = max(from, to)
    if (first == last && this[first].role.isMark) return first..last
    val depth = (first..last).minOf { this[it].depth }
    val firstOutermost = this[(first..last).first { this[it].depth == depth }].role
    val lastOutermost = this[(first..last).last { this[it].depth == depth }].role
    val start = if (firstOutermost == BlockNesting.Role.ELSE || firstOutermost == BlockNesting.Role.CLOSES) {
        (first - 1 downTo 0).firstOrNull { this[it].depth == depth && this[it].role == BlockNesting.Role.OPENS } ?: first
    } else {
        first
    }
    val end = if (lastOutermost == BlockNesting.Role.OPENS || lastOutermost == BlockNesting.Role.ELSE) {
        (last + 1..lastIndex).firstOrNull { this[it].depth == depth && this[it].role == BlockNesting.Role.CLOSES } ?: lastIndex
    } else {
        last
    }
    return start..end
}

/**
 * Whether a Block of this role only marks a place in a section, or where one would end, and means nothing without it.
 */
internal val BlockNesting.Role.isMark
    get() = when (this) {
        BlockNesting.Role.PLAIN, BlockNesting.Role.OPENS -> false
        BlockNesting.Role.ELSE, BlockNesting.Role.CLOSES, BlockNesting.Role.STRAY -> true
    }
