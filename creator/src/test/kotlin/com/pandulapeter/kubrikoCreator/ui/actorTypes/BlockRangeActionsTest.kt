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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.gatedChange
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/**
 * Each action is made by the real commands, and undone in one step.
 */
class BlockRangeActionsTest {
    private val a = BlockDefinition.Log("a")
    private val b = BlockDefinition.Log("b")
    private val c = BlockDefinition.Log("c")
    private val section = listOf(BlockDefinition.If(), a, BlockDefinition.Else, b, BlockDefinition.End)

    private fun ballOf(blocks: List<BlockDefinition>) = ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = blocks)))

    private fun EditedType.rangeActions() = BlockTypeEditorActions(current, commands::dispatch, commands::dispatchIfValid).rangeActions(0)

    /**
     * Makes [change] of [blocks], checks that it leaves [after] in one step, and that undoing it brings every Block back.
     */
    private fun assertChange(blocks: List<BlockDefinition>, after: List<BlockDefinition>, selected: IntRange?, change: BlockRangeActions.(List<BlockDefinition>) -> BlockRangeOutcome?) {
        val edited = EditedType(ballOf(blocks))
        fun current() = edited.current.events.single().blocks
        val outcome = edited.rangeActions().change(blocks)
        assertEquals(BlockRangeOutcome.Done(after, selected), outcome)
        assertEquals(after, current())
        assertEquals(1, edited.undoableSteps)
        edited.commands.undo()
        assertEquals(blocks, current())
    }

    @Test
    fun aRunIsRemovedAndTheNextBlockSelected() {
        assertChange(listOf(a, b, c), listOf(c), selected = 0..0) { remove(it, 0..1) }
        assertChange(listOf(a, b, c), listOf(a, b), selected = 1..1) { remove(it, 2..2) }
        assertChange(section + c, listOf(c), selected = 0..0) { remove(it, 0..4) }
        assertChange(listOf(a), emptyList(), selected = IntRange.EMPTY) { remove(it, 0..0) }
    }

    @Test
    fun aMarkIsNeverSelectedAfterARemoval() {
        assertChange(listOf(BlockDefinition.If(), a, BlockDefinition.End), listOf(BlockDefinition.If(), BlockDefinition.End), selected = 0..0) { remove(it, 1..1) }
        assertEquals(0, blockAfterRemovalAt(0, listOf(BlockDefinition.End)), "unless there is nothing else")
        assertNull(blockAfterRemovalAt(0, emptyList()))
    }

    @Test
    fun aBlockOpeningASectionIsRemovedAloneToo() = assertChange(section, section.drop(1), selected = null) { removeOnly(it, 0) }

    @Test
    fun aRunIsDuplicatedAfterItself() {
        assertChange(listOf(a, b, c), listOf(a, b, a, b, c), selected = 2..3) { duplicate(it, 0..1) }
        assertChange(section + c, section + section + c, selected = 5..9) { duplicate(it, 0..4) }
    }

    @Test
    fun aSectionWithoutItsEndIsEndedBeforeItsCopy() {
        val open = listOf(BlockDefinition.If(), BlockDefinition.Repeat(), a)
        assertChange(open, open + BlockDefinition.End + BlockDefinition.End + open, selected = 5..7) { duplicate(it, 0..2) }
    }

    @Test
    fun whatIsPastedIsSelectedAndItsOpenSectionsAreEnded() {
        assertChange(listOf(a, b), listOf(a, c, c, b), selected = 1..2) { paste(it, 1, listOf(c, c)) }
        assertChange(emptyList(), listOf(c), selected = 0..0) { paste(it, 0, listOf(c)) }
        assertChange(listOf(a, b), listOf(a, BlockDefinition.If(), c, BlockDefinition.End, b), selected = 1..3) { paste(it, 1, listOf(BlockDefinition.If(), c)) }
    }

    @Test
    fun aRunMovesPastTheBlockBesideIt() {
        assertChange(listOf(a, b, c), listOf(b, a, c), selected = 1..1) { move(it, 0..0, isUp = false) }
        assertChange(listOf(a, b, c), listOf(b, c, a), selected = 0..1) { move(it, 1..2, isUp = true) }
        assertChange(section + c, listOf(c) + section, selected = 1..5) { move(it, 0..4, isUp = false) }
        assertChange(section + c, listOf(BlockDefinition.If(), a, BlockDefinition.Else, b, c, BlockDefinition.End), selected = 4..4) { move(it, 5..5, isUp = true) }
        assertChange(section, listOf(a, BlockDefinition.If(), BlockDefinition.Else, b, BlockDefinition.End), selected = 0..0) { move(it, 1..1, isUp = true) }
    }

    @Test
    fun aSectionWithoutItsEndMovedUpDoesNotTakeInWhatItPasses() =
        assertChange(listOf(a, BlockDefinition.If(), b), listOf(BlockDefinition.If(), b, BlockDefinition.End, a), selected = 0..2) { move(it, 1..2, isUp = true) }

    @Test
    fun aBlockOfASectionMovedWithANewEndIsStillWhatItWas() {
        val edited = EditedType(ballOf(listOf(a, BlockDefinition.If(), a)))
        val gate = CompletableDeferred<Unit>()
        val actions = BlockTypeEditorActions(edited.current, edited.commands::dispatch, edited.commands::dispatchIfValid)
        edited.commands.dispatch(gatedChange(gate))
        assertIs<BlockRangeOutcome.Done>(actions.rangeActions(0).move(edited.current.events.single().blocks, 1..2, isUp = true))
        actions.editBlock(0, 2, c)
        gate.complete(Unit)
        assertEquals(listOf(BlockDefinition.If(), c, BlockDefinition.End, a), edited.current.events.single().blocks)
        assertEquals(emptyList(), actions.refusedIn(EditorArea.BLOCKS))
    }

    @Test
    fun nothingIsAskedAtTheEdges() {
        val actions = BlockRangeActions(typeName = "Ball", eventIndex = 0, onCommandIfValid = { error("Asked for $it") })
        assertNull(actions.move(listOf(a, b), 0..0, isUp = true))
        assertNull(actions.move(listOf(a, b), 0..1, isUp = false))
    }

    /**
     * Something asked for, and what it leaves, or null when it is refused.
     */
    private class Change(val left: List<BlockDefinition>?, val ask: BlockRangeActions.(List<BlockDefinition>) -> BlockRangeOutcome?)

    /**
     * Asks for each of the [changes] of the [blocks] shown while an AI's change to [ahead] is being made, and checks what is left
     * once both are, and whether the change was refused then.
     */
    private fun assertAfter(ahead: List<BlockDefinition>, vararg changes: Change) {
        val blocks = listOf(a, b, c)
        changes.forEachIndexed { index, change ->
            val edited = EditedType(ballOf(blocks))
            val gate = CompletableDeferred<Unit>()
            val actions = BlockTypeEditorActions(edited.current, edited.commands::dispatch, edited.commands::dispatchIfValid)
            edited.commands.dispatch(gatedChange(gate, ballOf(ahead)))
            assertIs<BlockRangeOutcome.Done>(change.ask(actions.rangeActions(0), blocks))
            gate.complete(Unit)
            assertEquals(change.left ?: ahead, edited.current.events.single().blocks, "Change $index")
            assertEquals(if (change.left == null) 1 else 0, actions.refusedEdits.of(edited.current, EditorArea.BLOCKS).size, "Change $index is refused where it was asked for")
        }
    }

    @Test
    fun aRunAskedForBeforeAnAisChangeLandsIsTheSameBlocksAfterIt() {
        val stop = BlockDefinition.Stop()
        assertAfter(
            ahead = listOf(stop, a, b, c),
            Change(listOf(stop, a)) { remove(it, 1..2) },
            Change(listOf(stop, a, c)) { remove(it, 1..1) },
            Change(listOf(stop, a, c)) { removeOnly(it, 1) },
            Change(listOf(stop, a, b, b, c)) { duplicate(it, 1..1) },
            Change(listOf(stop, a, b, c, b)) { paste(it, 3, listOf(b)) },
            Change(listOf(stop, b, a, c)) { move(it, 1..1, isUp = true) },
            Change(listOf(stop, c, a, b)) { move(it, 0..1, isUp = false) },
        )
    }

    @Test
    fun aRunThatIsGoneByItsTurnIsRefusedWhereItWasAskedFor() = assertAfter(
        ahead = listOf(a, c),
        Change(null) { remove(it, 1..2) },
        Change(null) { remove(it, 1..1) },
        Change(null) { move(it, 1..1, isUp = true) },
        Change(listOf(a, b, c)) { duplicate(it, 1..1) },
    )

    @Test
    fun aRefusalSaysWhy() {
        val rejection = Rejection(CommandProblem.BLOCKS_NOTHING_TO_REPLACE)
        assertEquals(BlockRangeOutcome.Refused(rejection), BlockRangeActions(typeName = "Ball", eventIndex = 0, onCommandIfValid = { rejection }).duplicate(listOf(a), 0..0))
    }
}
