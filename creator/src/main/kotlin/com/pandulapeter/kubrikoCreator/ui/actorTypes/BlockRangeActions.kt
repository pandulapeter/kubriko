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
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.PutBlocksBack
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ReplaceBlocks
import com.pandulapeter.kubrikoCreator.commands.actorTypes.TurnIntoBlock

/**
 * What the keys and menus do to a run of whole Blocks ([closedRange]) of the Event at [eventIndex] of the type [typeName], each
 * as one undo step. Every function takes the Blocks as they are shown.
 *
 * @param onCommandIfValid Applies a command unless it is rejected, returning why it was.
 */
internal class BlockRangeActions(
    private val typeName: String,
    private val eventIndex: Int,
    private val onCommandIfValid: (Invocation<*>) -> Rejection?,
) {
    /**
     * Removes the Blocks at [range], after which the one that took their place is selected.
     */
    fun remove(blocks: List<BlockDefinition>, range: IntRange): BlockRangeOutcome {
        if (range.first == range.last) return removal(blocks, range.first, isNextSelected = true)
        val after = blocks.replaced(range.first, range.count(), emptyList())
        return dispatch(replacement(range.first, range.count()), after, after.selectedAfterRemovalAt(range.first))
    }

    /**
     * Removes the Block at [index] alone, leaving what is in the section it opens.
     */
    fun removeOnly(blocks: List<BlockDefinition>, index: Int): BlockRangeOutcome = removal(blocks, index, isNextSelected = false)

    private fun removal(blocks: List<BlockDefinition>, index: Int, isNextSelected: Boolean): BlockRangeOutcome {
        val after = blocks.replaced(index, 1, emptyList())
        return dispatch(Invocation(RemoveBlock, RemoveBlock.Input(typeName, eventIndex, index)), after, if (isNextSelected) after.selectedAfterRemovalAt(index) else null)
    }

    /**
     * Adds a copy of the Blocks at [range] right after them, and selects it. Sections in them without an end Block are
     * ended first, or the copy would run inside them.
     */
    fun duplicate(blocks: List<BlockDefinition>, range: IntRange): BlockRangeOutcome {
        val copy = blocks.slice(range)
        val ends = copy.missingEnds()
        val index = range.last + 1
        return dispatch(replacement(index, 0, ends + copy), blocks.replaced(index, 0, ends + copy), (index + ends.size).let { it until it + copy.size })
    }

    /**
     * Adds the [pasted] Blocks at [index], and selects them. Sections in them without an end Block are ended, or what comes
     * after them would run inside them.
     */
    fun paste(blocks: List<BlockDefinition>, index: Int, pasted: List<BlockDefinition>): BlockRangeOutcome {
        val added = pasted + pasted.missingEnds()
        return dispatch(replacement(index, 0, added), blocks.replaced(index, 0, added), index until index + added.size)
    }

    /**
     * Moves the Blocks at [range] past the Block above or below them, into or out of a section where that opens or ends one, or
     * does nothing (null) at the edges. Sections in them without an end Block are ended as they are moved up, or the Block they
     * pass would run inside them.
     */
    fun move(blocks: List<BlockDefinition>, range: IntRange, isUp: Boolean): BlockRangeOutcome? {
        val passed = if (isUp) range.first - 1 else range.last + 1
        if (passed !in blocks.indices) return null
        val ends = blocks.slice(range).missingEnds()
        val moved = blocks.slice(range) + ends
        val index = if (isUp) passed else range.first
        val placed = if (isUp) moved + blocks[passed] else listOf(blocks[passed]) + moved
        val selected = (if (isUp) index else index + 1).let { it until it + moved.size }
        val invocation = when {
            ends.isNotEmpty() -> {
                val run = List(range.count()) { if (isUp) it + 1 else it } + ends.map { null }
                replacement(index, range.count() + 1, placed, origins = if (isUp) run + 0 else listOf(range.count()) + run)
            }
            range.first == range.last -> moving(range.first, passed)
            // The other way around, so that every Block of the run stays what it is, whatever else happens to it meanwhile.
            else -> moving(passed, if (isUp) range.last else range.first)
        }
        return dispatch(invocation, blocks.replaced(index, range.count() + 1, placed), selected)
    }

    /**
     * What turning the Blocks at [range] into the custom Block [customBlock] of [owner] is asked as.
     */
    fun turning(range: IntRange, customBlock: String, owner: String, parameters: Map<Int, String>, replacesElsewhere: Boolean) =
        TurnIntoBlock.Input(typeName, eventIndex, range.first, range.count(), customBlock, owner, parameters, replacesElsewhere)

    fun turnIntoBlock(input: TurnIntoBlock.Input): Rejection? = onCommandIfValid(Invocation(TurnIntoBlock, input))

    /**
     * Puts the Blocks of the custom Block the Block at [index] calls in its place, or [everywhere] it is called.
     */
    fun putBlocksBack(index: Int, everywhere: Boolean): Rejection? = onCommandIfValid(Invocation(PutBlocksBack, puttingBack(index, everywhere)))

    fun puttingBack(index: Int, everywhere: Boolean) = PutBlocksBack.Input(typeName, eventIndex, index, everywhere)

    /**
     * Asks for the change [invocation] makes, which leaves [after].
     */
    private fun dispatch(invocation: Invocation<*>, after: List<BlockDefinition>, selected: IntRange?): BlockRangeOutcome =
        onCommandIfValid(invocation)?.let(BlockRangeOutcome::Refused) ?: BlockRangeOutcome.Done(after, selected)

    private fun List<BlockDefinition>.selectedAfterRemovalAt(index: Int) = blockAfterRemovalAt(index, this)?.let { it..it } ?: IntRange.EMPTY

    private fun moving(index: Int, targetIndex: Int) = Invocation(MoveBlock, MoveBlock.Input(typeName, eventIndex, index, targetIndex))

    private fun replacement(index: Int, count: Int, blocks: List<BlockDefinition> = emptyList(), origins: List<Int?>? = null) =
        Invocation(ReplaceBlocks, ReplaceBlocks.Input(typeName, eventIndex, index, count, blocks, origins))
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
