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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BlockEventDropTest {
    private val ifBlock = BlockDefinition.If()
    private var events = listOf(
        EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Stop(), ifBlock, BlockDefinition.RemoveSelf, BlockDefinition.Else, BlockDefinition.End)),
        EventDefinition(EventType.COLLISION, otherActorType = "Ball", blocks = listOf(BlockDefinition.RemoveOther, ifBlock, BlockDefinition.RemoveOther, BlockDefinition.End)),
        EventDefinition(EventType.ADDED_TO_SCENE),
    )
    private val scope = BlockScope("Ball", actorTypeNames = listOf("Ball", "Enemy"))
    private var keys = listOf(10L, 11L, 12L)
    private val dropsInto = mutableListOf<Pair<DraggedBlock, Int>>()
    private val successes = mutableListOf<() -> Unit>()
    private val dropsInList = mutableListOf<Pair<DraggedBlock, Int>>()
    private var shownEventIndex: Int? = 0
    private var now = 0L
    private val drop = BlockEventDrop(
        scope = { scope },
        events = { events },
        shownEventIndex = { shownEventIndex },
        eventIndexOf = { key -> keys.indexOf(key).takeIf { it >= 0 } },
        onDrop = { block, gap -> dropsInList += block to gap },
        onDropInto = { block, index, _, onSuccess ->
            dropsInto += block to index
            successes += onSuccess
        },
        clock = { now },
    ).apply {
        place(10L, Rect(0f, 0f, 100f, 40f))
        place(11L, Rect(0f, 40f, 100f, 80f))
        place(12L, Rect(0f, 80f, 100f, 120f))
    }
    private val stop = DraggedBlock.Existing(0, BlockDefinition.Stop())

    private fun dropAt(block: DraggedBlock, at: Offset) {
        drop.dragState.start(block, Offset(500f, 500f))
        drop.dragState.moveTo(at)
        drop.dragState.end()
    }

    @Test
    fun aBlockLetGoOverAnotherEventsRowGoesIntoItAndLightsItUpOnceMade() {
        drop.dragState.start(stop, Offset(500f, 500f))
        drop.dragState.moveTo(Offset(50f, 100f))
        assertEquals(12L, drop.hoveredKey)
        assertEquals(BlockDropLook.HOVERED, drop.lookOf(12L, 2))
        assertEquals(BlockDropLook.NONE, drop.lookOf(11L, 1))
        assertEquals(BlockDropLook.NONE, drop.lookOf(10L, 0))
        drop.dragState.end()
        assertEquals(listOf<Pair<DraggedBlock, Int>>(stop to 2), dropsInto)
        assertNull(drop.flashKeyOf(12L))
        successes.single().invoke()
        val first = assertNotNull(drop.flashKeyOf(12L))
        assertNull(drop.flashKeyOf(11L))
        successes.single().invoke()
        assertNotSame(first, drop.flashKeyOf(12L))
        assertNull(drop.hoveredKey)
        assertEquals(BlockDropLook.NONE, drop.lookOf(12L, 2))
        now += 2_000_000_000L
        assertNull(drop.flashKeyOf(12L))
    }

    @Test
    fun aBlockNoLongerWhereItWasDraggedFromGoesNowhere() {
        events = listOf(events[0].copy(blocks = listOf(BlockDefinition.RemoveSelf) + events[0].blocks)) + events.drop(1)
        dropAt(stop, Offset(50f, 100f))
        assertTrue(dropsInto.isEmpty())
    }

    @Test
    fun theOutlineFollowsARowThatMovesUnderAStillPointer() {
        drop.dragState.start(stop, Offset(500f, 500f))
        drop.dragState.moveTo(Offset(50f, 100f))
        assertEquals(12L, drop.hoveredKey)
        drop.place(12L, Rect(0f, 120f, 100f, 160f))
        drop.place(11L, Rect(0f, 80f, 100f, 120f))
        assertEquals(11L, drop.hoveredKey)
    }

    @Test
    fun theEventIsFoundByItsKeyWhenTheBlockIsLetGo() {
        events = listOf(EventDefinition(EventType.KEY_PRESSED)) + events
        keys = listOf(9L) + keys
        shownEventIndex = 1
        dropAt(stop, Offset(50f, 100f))
        assertEquals(listOf<Pair<DraggedBlock, Int>>(stop to 3), dropsInto)
    }

    @Test
    fun anIfBlockGoesOnlyWhereEveryBlockOfItsSectionCanAndAnElseOrEndBlockNowhere() {
        shownEventIndex = 1
        drop.dragState.start(DraggedBlock.Existing(1, ifBlock), Offset.Zero)
        assertEquals(BlockDropLook.REFUSED, drop.lookOf(10L, 0))
        drop.dragState.cancel()
        shownEventIndex = 0
        dropAt(DraggedBlock.Existing(1, ifBlock), Offset(50f, 60f))
        dropAt(DraggedBlock.Existing(3, BlockDefinition.Else), Offset(50f, 100f))
        dropAt(DraggedBlock.Existing(4, BlockDefinition.End), Offset(50f, 100f))
        assertEquals(listOf<Pair<DraggedBlock, Int>>(DraggedBlock.Existing(1, ifBlock) to 1), dropsInto)
    }

    @Test
    fun aBlockGoesNowhereOverItsOwnEventAnEventThatDoesNotAllowItOrNoRow() {
        dropAt(stop, Offset(50f, 10f))
        shownEventIndex = 1
        dropAt(DraggedBlock.Existing(0, BlockDefinition.RemoveOther), Offset(50f, 100f))
        dropAt(stop, Offset(50f, 300f))
        assertTrue(dropsInto.isEmpty())
        assertTrue(dropsInList.isEmpty())
    }

    @Test
    fun aNewBlockFromThePaletteGoesIntoAnyEventThatAllowsItTheShownOneToo() {
        dropAt(DraggedBlock.New(BlockKind.STOP.createDefault()), Offset(50f, 10f))
        dropAt(DraggedBlock.New(BlockKind.REMOVE_OTHER.createDefault()), Offset(50f, 60f))
        dropAt(DraggedBlock.New(BlockKind.REMOVE_OTHER.createDefault()), Offset(50f, 100f))
        assertEquals(listOf<Pair<DraggedBlock, Int>>(DraggedBlock.New(BlockKind.STOP.createDefault()) to 0, DraggedBlock.New(BlockKind.REMOVE_OTHER.createDefault()) to 1), dropsInto)
    }

    @Test
    fun aForgottenRowTakesNothing() {
        drop.forget(12L)
        dropAt(stop, Offset(50f, 100f))
        assertNull(drop.hoveredKey)
        assertTrue(dropsInto.isEmpty())
    }

    @Test
    fun whatAnEventMakesOfADraggedBlock() {
        val shown = events[0].blocks
        val stopBlocks = draggedBlocksOf(stop, shown)
        assertEquals(listOf<BlockDefinition>(BlockDefinition.Stop()), stopBlocks)
        assertEquals(shown.subList(1, 5), draggedBlocksOf(DraggedBlock.Existing(1, ifBlock), shown))
        assertNull(draggedBlocksOf(DraggedBlock.Existing(3, BlockDefinition.Else), shown))
        assertNull(draggedBlocksOf(DraggedBlock.Existing(9, BlockDefinition.Stop()), shown))
        assertNull(draggedBlocksOf(DraggedBlock.Existing(2, BlockDefinition.Stop()), shown))
        assertEquals(BlockDrop.SOURCE, blockDropOf(stop, 0, stopBlocks, 0, events[0], scope))
        assertEquals(BlockDrop.ACCEPTED, blockDropOf(stop, 0, stopBlocks, 1, events[1], scope))
        assertEquals(BlockDrop.REFUSED, blockDropOf(stop, 0, stopBlocks, 5, null, scope))
        assertEquals(BlockDrop.REFUSED, blockDropOf(stop, 0, null, 1, events[1], scope))
        assertEquals(BlockDrop.REFUSED, blockDropOf(DraggedBlock.New(BlockKind.STOP.createDefault()), null, listOf(BlockDefinition.Stop()), 0, events[0], BlockScope("Game", BlockTypeKind.MANAGER)))
    }

    @Test
    fun aBlockAboutTheOtherActorGoesIntoTheLastSectionThatHasOne() {
        val remove = DraggedBlock.New(BlockDefinition.RemoveOther)
        val blocks = listOf(BlockDefinition.WithActors("Enemy"), BlockDefinition.Stop(), BlockDefinition.End, BlockDefinition.Stop())
        val event = EventDefinition(EventType.EVERY_FRAME, blocks = blocks)
        assertEquals(2, scope.gapFor(remove.block, event))
        assertEquals(BlockDrop.ACCEPTED, blockDropOf(remove, null, listOf(remove.block), 0, event, scope))
        assertNull(scope.gapFor(BlockDefinition.Stop(), event))
        assertNull(scope.gapFor(remove.block, event.copy(blocks = listOf(BlockDefinition.WithActors(), BlockDefinition.End))))
        val section = listOf(BlockDefinition.WithActors("Enemy"), BlockDefinition.RemoveOther, BlockDefinition.End)
        assertEquals(BlockDrop.ACCEPTED, blockDropOf(DraggedBlock.Existing(0, section.first()), 1, section, 0, EventDefinition(EventType.EVERY_FRAME), scope))
    }

    @Test
    fun aBlockThatTakesTimeGoesBeforeTheWithActorsSectionsStillOpenAndIsNeverDroppedIntoOne() {
        val guard = BlockScope("Guard", actorTypeNames = listOf("Guard"), stateNames = listOf("patrolling"))
        val wait = DraggedBlock.New(TimeBlock.Wait())
        val open = EventDefinition(EventType.STATE_ROUTINE, state = "patrolling", blocks = listOf(BlockDefinition.Stop(), BlockDefinition.WithActors("Guard"), BlockDefinition.Stop(), BlockDefinition.WithActors("Guard")))
        assertEquals(1, guard.gapFor(wait.block, open))
        assertEquals(BlockDrop.ACCEPTED, blockDropOf(wait, null, listOf(wait.block), 0, open, guard))
        val closed = open.copy(blocks = open.blocks + BlockDefinition.End + BlockDefinition.End)
        assertNull(guard.gapFor(wait.block, closed))
        assertEquals(BlockDrop.ACCEPTED, blockDropOf(wait, null, listOf(wait.block), 0, closed, guard))
        assertEquals(1, guard.gapFor(wait.block, closed.copy(blocks = closed.blocks.dropLast(1))), "Before the section still open, around the closed one.")
    }
}
