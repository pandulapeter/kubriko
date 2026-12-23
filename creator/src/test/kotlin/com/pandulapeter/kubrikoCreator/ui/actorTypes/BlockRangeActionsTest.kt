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
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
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

    /**
     * Makes [change] of [blocks], checks that it leaves [after] in one step, and that undoing it brings every Block back.
     */
    private fun assertChange(blocks: List<BlockDefinition>, after: List<BlockDefinition>, selected: IntRange?, change: BlockRangeActions.(List<BlockDefinition>) -> BlockRangeOutcome?) {
        val edited = EditedType(ballOf(blocks))
        fun current() = edited.current.events.single().blocks
        val outcome = BlockRangeActions(eventIndex = 0, currentDefinition = { edited.current }, edited.commands::dispatchIfValid).change(blocks)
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
    fun nothingIsAskedAtTheEdgesNorOfBlocksThatAreOthersByNow() {
        val actions = BlockRangeActions(eventIndex = 0, currentDefinition = { ballOf(listOf(a, b)) }, onCommandIfValid = { error("Asked for $it") })
        assertNull(actions.move(listOf(a, b), 0..0, isUp = true))
        assertNull(actions.move(listOf(a, b), 0..1, isUp = false))
        assertNull(actions.remove(listOf(b, a), 0..0))
        assertNull(actions.duplicate(listOf(a), 0..0))
    }

    @Test
    fun aRunAskedForBeforeAnAisChangeLandsIsNotTakenFromTheBlocksInItsPlace() {
        val blocks = listOf(a, b, c)
        val changes = listOf<BlockRangeActions.() -> BlockRangeOutcome?>(
            { remove(blocks, 1..2) },
            { remove(blocks, 1..1) },
            { removeOnly(blocks, 1) },
            { duplicate(blocks, 1..1) },
            { paste(blocks, 2, listOf(b)) },
            { move(blocks, 1..1, isUp = true) },
            { move(blocks, 0..1, isUp = false) },
        )
        changes.forEach { change ->
            val edited = EditedType(ballOf(blocks))
            val gate = CompletableDeferred<Unit>()
            val shifted = listOf(BlockDefinition.Stop()) + blocks
            edited.commands.dispatch(Invocation(gatedChange(gate, ballOf(shifted)), NoInput))
            assertIs<BlockRangeOutcome.Done>(BlockRangeActions(eventIndex = 0, currentDefinition = { edited.current }, edited.commands::dispatchIfValid).change())
            gate.complete(Unit)
            assertEquals(shifted, edited.current.events.single().blocks)
        }
    }

    /**
     * An AI's change that holds the change lock until [gate], and leaves [definition].
     */
    private fun gatedChange(gate: CompletableDeferred<Unit>, definition: ActorTypeDefinition) = object : WriteCommand<NoInput> {
        override val name = "gated"
        override val description = "gated"
        override val inputSerializer = NoInput.serializer()

        override fun validate(context: CommandContext, input: NoInput): Rejection? = null

        override fun retainedBytes(input: NoInput): Long = 0

        @OptIn(EditorMutation::class)
        override suspend fun apply(context: CommandContext, input: NoInput): Applied {
            gate.await()
            context.blockTypes!!.put(definition)
            return Applied(inverse = null)
        }
    }

    @Test
    fun aRefusalSaysWhy() {
        val rejection = Rejection(CommandProblem.BLOCKS_NOTHING_TO_REPLACE)
        assertEquals(BlockRangeOutcome.Refused(rejection), BlockRangeActions(eventIndex = 0, currentDefinition = { ballOf(listOf(a)) }, onCommandIfValid = { rejection }).duplicate(listOf(a), 0..0))
    }
}
