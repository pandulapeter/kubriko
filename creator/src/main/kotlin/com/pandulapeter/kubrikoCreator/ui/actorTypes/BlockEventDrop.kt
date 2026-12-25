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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.hasActorsFor
import com.pandulapeter.kubrikoCreator.actors.indexWhere
import com.pandulapeter.kubrikoCreator.actors.indexWithOther
import com.pandulapeter.kubrikoCreator.actors.isAvailableIn
import com.pandulapeter.kubrikoCreator.actors.needsOther
import com.pandulapeter.kubrikoCreator.actors.scopeAfter
import com.pandulapeter.kubrikoCreator.actors.scopesOf
import com.pandulapeter.kubrikoCreator.actors.takesTime
import com.pandulapeter.kubrikoCreator.actors.waitProblem
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocks

/**
 * The Blocks dragged in the type editor ([dragState]): dropped into the shown Event's list, or onto a row of the Event
 * list, which puts the Block (one that opens a section with the section) at the end of that Event. It knows where those rows
 * are, by their Events' keys, and which Event a Block just went into, which its row lights up for a moment.
 *
 * @param scope What the type's Blocks can refer to.
 * @param myBlocks The user's own Blocks, which may be dragged too.
 * @param events The type's Events as they are now.
 * @param shownEventIndex The Event whose Blocks are shown, which those Blocks are dragged from.
 * @param eventIndexOf The index of the Event of a key now, or null if it is gone.
 * @param onDrop Called with a Block dropped into the shown Event's list and the gap it was dropped in.
 * @param onDropInto Called with a Block dropped onto another Event that can take it, that Event's index, the gap among its
 *   Blocks it was dropped in, or null for wherever it goes there, and what to call once the change is made.
 */
@Stable
internal class BlockEventDrop(
    private val scope: () -> BlockScope,
    private val events: () -> List<EventDefinition>,
    private val shownEventIndex: () -> Int?,
    private val eventIndexOf: (Long) -> Int?,
    private val onDrop: (DraggedBlock, gap: Int) -> Unit,
    private val onDropInto: (DraggedBlock, eventIndex: Int, gap: Int?, onSuccess: () -> Unit) -> Unit,
    private val clock: () -> Long = System::nanoTime,
    private val myBlocks: () -> MyBlocks = { MyBlocks() },
) {
    private val rows = mutableStateMapOf<Long, Rect>()

    val dragState = BlockDragState(onDrop = ::dropInList, onDropOutside = ::dropOutside)

    /**
     * Where each gap of the list is while it shows the Blocks of every Event ([TypePageLayout.placeOf]), or null while it shows
     * only those of the Event shown.
     */
    var placeOfGap: ((gap: Int) -> TypePageLayout.Place?)? = null

    /**
     * Whether the Event at [index] takes the Block being dragged.
     */
    fun isTakenBy(index: Int) = dragState.dragged?.let { dropOf(it, draggedBlocks, index) != BlockDrop.REFUSED } == true

    /**
     * The key of the Event the pointer is over while a Block is dragged, or null.
     */
    val hoveredKey by derivedStateOf {
        val pointer = dragState.pointer
        if (dragState.dragged == null) null else keyAt(pointer)
    }

    private val draggedBlocks by derivedStateOf { dragState.dragged?.let(::blocksOf) }

    private var dropped by mutableStateOf<DroppedInto?>(null)

    fun place(key: Long, bounds: Rect) {
        if (rows[key] != bounds) rows[key] = bounds
    }

    fun forget(key: Long) {
        rows.remove(key)
    }

    /**
     * How the row of the Event at [index], keyed [key], shows the Block being dragged.
     */
    fun lookOf(key: Long, index: Int): BlockDropLook = when (dropOf(dragState.dragged ?: return BlockDropLook.NONE, draggedBlocks, index)) {
        BlockDrop.SOURCE -> BlockDropLook.NONE
        BlockDrop.REFUSED -> BlockDropLook.REFUSED
        BlockDrop.ACCEPTED -> if (hoveredKey == key) BlockDropLook.HOVERED else BlockDropLook.NONE
    }

    /**
     * What lights up the row of the Event keyed [key] for a moment after a Block went into it, or null.
     */
    fun flashKeyOf(key: Long): Any? = dropped?.takeIf { it.key == key && clock() - it.at < DROPPED_DURATION_IN_NANOSECONDS }

    private fun keyAt(at: Offset) = rows.entries.firstOrNull { it.value.contains(at) }?.key

    private fun blocksOf(dragged: DraggedBlock) = draggedBlocksOf(dragged, shownEventIndex()?.let(events()::getOrNull)?.blocks.orEmpty())

    private fun dropOf(dragged: DraggedBlock, blocks: List<BlockDefinition>?, index: Int) = blockDropOf(dragged, shownEventIndex(), blocks, index, events().getOrNull(index), scope(), myBlocks())

    private fun dropInList(block: DraggedBlock, gap: Int) {
        val placeOfGap = placeOfGap ?: return onDrop(block, gap)
        val place = placeOfGap(gap) ?: return
        when {
            place.eventIndex == shownEventIndex() -> onDrop(block, place.blockIndex)
            dropOf(block, blocksOf(block), place.eventIndex) == BlockDrop.ACCEPTED -> onDropInto(block, place.eventIndex, place.blockIndex) {}
        }
    }

    private fun dropOutside(block: DraggedBlock, at: Offset) {
        val key = keyAt(at) ?: return
        val index = eventIndexOf(key) ?: return
        if (dropOf(block, blocksOf(block), index) == BlockDrop.ACCEPTED) onDropInto(block, index, null) { dropped = DroppedInto(key, clock()) }
    }

    /**
     * The Event a Block went into, and when; a class rather than a data class, so the same Event lights up again for the
     * next one.
     */
    private class DroppedInto(val key: Long, val at: Long)

    private companion object {
        const val DROPPED_DURATION_IN_NANOSECONDS = 2_000_000_000L
    }
}

/**
 * How an Event's row shows a Block being dragged: as where it would go, as an Event that can't take it, or as usual.
 */
internal enum class BlockDropLook {
    NONE,
    HOVERED,
    REFUSED,
}

/**
 * What an Event makes of a Block dropped on its row: the Event it comes from, one it can't go into, or one it can.
 */
internal enum class BlockDrop {
    SOURCE,
    REFUSED,
    ACCEPTED,
}

/**
 * The Blocks that would go into another Event with [dragged], from the shown Event holding [shownBlocks]: a new
 * one, a Block with its section, or null for a Block that can't go (an else or end Block, or one no longer where it
 * was dragged from).
 */
internal fun draggedBlocksOf(dragged: DraggedBlock, shownBlocks: List<BlockDefinition>): List<BlockDefinition>? = when (dragged) {
    is DraggedBlock.New -> listOf(dragged.block)
    is DraggedBlock.Existing -> dragged.index.takeIf { shownBlocks.getOrNull(it) == dragged.block }
        ?.let { BlockNesting.movingBetweenEvents(shownBlocks, it) }
        ?.indexes?.map(shownBlocks::get)
}

/**
 * What the Event at [index] ([event], null if there is none) of the type [scope] is about makes of [dragged], taking
 * [blocks] ([draggedBlocksOf]), while the Event at [shownIndex] is shown: a Block of the shown Event goes only into another
 * one, and only into one that allows every Block it takes along.
 */
internal fun blockDropOf(dragged: DraggedBlock, shownIndex: Int?, blocks: List<BlockDefinition>?, index: Int, event: EventDefinition?, scope: BlockScope, myBlocks: MyBlocks = MyBlocks()) = when {
    dragged is DraggedBlock.Existing && index == shownIndex -> BlockDrop.SOURCE
    event == null || blocks == null || !scope.allows(blocks, event, myBlocks) -> BlockDrop.REFUSED
    else -> BlockDrop.ACCEPTED
}

/**
 * Whether [event] of the type [this] scope is about allows every one of [blocks] where they would go: last, or where there
 * is another Actor, if the Block needs one, and where something can wait for it, if it takes time ([canHoldTakingTime]), as one of [myBlocks] may too.
 */
internal fun BlockScope.allows(blocks: List<BlockDefinition>, event: EventDefinition, myBlocks: MyBlocks = MyBlocks()): Boolean {
    val before = event.blocks.take(gapFor(blocks.first(), event, myBlocks) ?: event.blocks.size)
    val scopes = forEvent(event).scopesOf(before + blocks).drop(before.size)
    return blocks.indices.all { blocks[it].isAvailableIn(event.type, kind, hasOther = scopes[it].otherActor != null) && scopes[it].hasActorsFor(blocks[it]) && scopes[it].canHoldTakingTime(blocks[it]) && (scopes[it].waitProblem == null || !myBlocks.takesTime(blocks[it])) }
}

/**
 * Where [block] goes in [event] of the type [this] scope is about when it isn't placed by hand: null for last, unless it
 * needs another Actor, which there may be only in a With Actors section, or takes time, which it can't in one, so it goes
 * before the With Actors sections still open at the end.
 */
internal fun BlockScope.gapFor(block: BlockDefinition, event: EventDefinition, myBlocks: MyBlocks = MyBlocks()): Int? = forEvent(event).let { scope ->
    when {
        block.takesTime(scope) || myBlocks.takesTime(block) -> (event.blocks.size downTo 0).first { !scope.scopeAfter(event.blocks.take(it)).isAmongActors }.takeIf { it < event.blocks.size }
        block.needsOther -> scope.indexWithOther(event.blocks)
        scope.scopeAfter(event.blocks).hasActorsFor(block) -> null
        else -> scope.indexWhere(event.blocks) { it.hasActorsFor(block) }
    }
}

/**
 * Makes the row of the Event keyed [key] a place [drop]'s Blocks can be dropped on.
 */
@Composable
internal fun Modifier.blockDropRow(drop: BlockEventDrop?, key: Long): Modifier {
    if (drop == null) return this
    DisposableEffect(drop, key) { onDispose { drop.forget(key) } }
    return onGloballyPositioned { drop.place(key, it.boundsInRoot()) }
}
