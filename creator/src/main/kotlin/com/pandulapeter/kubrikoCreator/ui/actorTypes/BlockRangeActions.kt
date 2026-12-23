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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.ExpectedPlaces
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ReplaceBlocks

/**
 * What the keys and menus do to a run of whole Blocks ([closedRange]) of the Event at [eventIndex], each as one undo step.
 * Every function takes the Blocks as they are shown, and does nothing (null) once they are others ([currentDefinition]), as
 * when the AI just changed them, since the run would be of other Blocks then. A change waiting for the AI's is refused for
 * the same reason once its turn comes ([ExpectedPlaces]).
 *
 * @param onCommandIfValid Applies a command unless it is rejected, returning why it was.
 */
internal class BlockRangeActions(
    private val eventIndex: Int,
    private val currentDefinition: () -> BlockTypeDefinition?,
    private val onCommandIfValid: (Invocation<*>) -> Rejection?,
) {
    /**
     * Removes the Blocks at [range], after which the one that took their place is selected.
     */
    fun remove(blocks: List<BlockDefinition>, range: IntRange): BlockRangeOutcome? {
        val after = blocks.replaced(range.first, range.count(), emptyList())
        val selected = blockAfterRemovalAt(range.first, after)?.let { it..it } ?: IntRange.EMPTY
        return dispatch(blocks, after, selected, range.toSet()) {
            if (range.first == range.last) removal(it, range.first) else replacement(it, range.first, range.count())
        }
    }

    /**
     * Removes the Block at [index] alone, leaving what is in the section it opens.
     */
    fun removeOnly(blocks: List<BlockDefinition>, index: Int): BlockRangeOutcome? = dispatch(blocks, blocks.replaced(index, 1, emptyList()), selected = null, setOf(index)) { removal(it, index) }

    /**
     * Adds a copy of the Blocks at [range] right after them, and selects it. Sections in them without an end Block are
     * ended first, or the copy would run inside them.
     */
    fun duplicate(blocks: List<BlockDefinition>, range: IntRange): BlockRangeOutcome? {
        val copy = blocks.slice(range)
        val ends = copy.missingEnds()
        val index = range.last + 1
        return dispatch(blocks, blocks.replaced(index, 0, ends + copy), (index + ends.size).let { it until it + copy.size }, placeBefore(index)) { replacement(it, index, 0, ends + copy) }
    }

    /**
     * Adds the [pasted] Blocks at [index], and selects them. Sections in them without an end Block are ended, or what comes
     * after them would run inside them.
     */
    fun paste(blocks: List<BlockDefinition>, index: Int, pasted: List<BlockDefinition>): BlockRangeOutcome? {
        val added = pasted + pasted.missingEnds()
        return dispatch(blocks, blocks.replaced(index, 0, added), index until index + added.size, placeBefore(index)) { replacement(it, index, 0, added) }
    }

    /**
     * Moves the Blocks at [range] past the Block above or below them, into or out of a section where that opens or ends one.
     * Sections in them without an end Block are ended as they are moved up, or the Block they pass would run inside them.
     */
    fun move(blocks: List<BlockDefinition>, range: IntRange, isUp: Boolean): BlockRangeOutcome? {
        val passed = if (isUp) range.first - 1 else range.last + 1
        if (passed !in blocks.indices) return null
        val moved = blocks.slice(range).let { it + it.missingEnds() }
        val index = if (isUp) passed else range.first
        val placed = if (isUp) moved + blocks[passed] else listOf(blocks[passed]) + moved
        val selected = (if (isUp) index else index + 1).let { it until it + moved.size }
        val after = blocks.replaced(index, range.count() + 1, placed)
        return dispatch(blocks, after, selected, (index..index + range.count()).toSet()) { type ->
            if (moved.size == 1) Invocation(MoveBlock, MoveBlock.Input(type, eventIndex, range.first, passed)) else replacement(type, index, range.count() + 1, placed)
        }
    }

    /**
     * Asks for the change [invocation] makes of the type it is given the name of, which leaves [after].
     *
     * @param places The Blocks of [blocks] it is about.
     */
    private fun dispatch(
        blocks: List<BlockDefinition>,
        after: List<BlockDefinition>,
        selected: IntRange?,
        places: Set<Int>,
        invocation: (typeName: String) -> Invocation<*>,
    ): BlockRangeOutcome? {
        val definition = currentDefinition() ?: return null
        if (definition.events.getOrNull(eventIndex)?.blocks != blocks) return null
        val expected = ExpectedPlaces(definition, events = setOf(eventIndex), blocks = mapOf(eventIndex to places))
        return onCommandIfValid(invocation(definition.name).copy(expected = expected))?.let(BlockRangeOutcome::Refused) ?: BlockRangeOutcome.Done(after, selected)
    }

    private fun removal(typeName: String, index: Int) = Invocation(RemoveBlock, RemoveBlock.Input(typeName, eventIndex, index))

    private fun replacement(typeName: String, index: Int, count: Int, blocks: List<BlockDefinition> = emptyList()) =
        Invocation(ReplaceBlocks, ReplaceBlocks.Input(typeName, eventIndex, index, count, blocks))
}

/**
 * What the keys and menus do to the Blocks of the Event at [eventIndex], the same for as long as it is shown, so that typing in
 * a Block or dragging one doesn't compose every row again.
 */
@Composable
internal fun rememberRangeActions(actions: BlockTypeEditorActions, eventIndex: Int, currentDefinition: () -> BlockTypeDefinition?): BlockRangeActions {
    val latestDefinition by rememberUpdatedState(currentDefinition)
    return remember(actions, eventIndex) { actions.rangeActions(eventIndex, currentDefinition = { latestDefinition() }) }
}

/**
 * What came of asking for a change of an Event's Blocks.
 */
internal sealed interface BlockRangeOutcome {

    /**
     * It is made, or will be once an AI's change in progress is, and leaves the Event with [blocks], those at [selected] of
     * which are selected then (null for whichever are).
     */
    data class Done(val blocks: List<BlockDefinition>, val selected: IntRange?) : BlockRangeOutcome

    data class Refused(val rejection: Rejection) : BlockRangeOutcome
}

/**
 * The end Blocks that [this] run of whole Blocks is missing, for its sections that would run on to the end of the Event.
 */
internal fun List<BlockDefinition>.missingEnds(): List<BlockDefinition> = List(BlockNesting.of(this).second) { BlockDefinition.End }

/**
 * What a change adding something at [index] is about: what it goes after, or nothing at the start.
 */
internal fun placeBefore(index: Int): Set<Int> = if (index > 0) setOf(index - 1) else emptySet()

private fun List<BlockDefinition>.replaced(index: Int, count: Int, blocks: List<BlockDefinition>) = subList(0, index) + blocks + subList(index + count, size)

/**
 * The one of [blocks] to select where Blocks were removed at [index]: the next one, or the one before where a section or the
 * Event ends, since a mark of a section removed by the same key once more would break it.
 */
internal fun blockAfterRemovalAt(index: Int, blocks: List<BlockDefinition>): Int? {
    if (blocks.isEmpty()) return null
    val nesting = BlockNesting.of(blocks).first
    return listOf(index, index - 1).firstOrNull { it in nesting.indices && !nesting[it].role.isMark } ?: index.coerceAtMost(blocks.lastIndex)
}
