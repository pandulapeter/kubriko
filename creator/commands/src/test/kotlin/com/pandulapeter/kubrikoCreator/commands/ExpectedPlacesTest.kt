/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ReplaceBlocks
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventKey
import com.pandulapeter.kubrikoCreator.commands.managerTypes.EditText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RemoveText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Changes the user asks for while another change holds the change lock, which are about what was shown then.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExpectedPlacesTest {
    private val a = BlockDefinition.Log("a")
    private val b = BlockDefinition.Log("b")
    private val c = BlockDefinition.Log("c")
    private val new = BlockDefinition.Log("new")
    private val changedMeanwhile = Rejection(CommandProblem.CHANGED_MEANWHILE, "Ball")

    private fun everyFrame(vararg blocks: BlockDefinition) = EventDefinition(EventType.EVERY_FRAME, blocks = blocks.toList())

    private fun key(key: KeyChoice, vararg blocks: BlockDefinition) = EventDefinition(EventType.KEY_PRESSED, key = key, blocks = blocks.toList())

    /**
     * What is left of [shown], and what was refused, after an AI's change to [ahead], for which [queued] wait, each found
     * valid before it.
     */
    private fun after(shown: List<EventDefinition>, ahead: List<EventDefinition>, vararg queued: Invocation<*>): Pair<List<EventDefinition>, List<Rejection>> {
        val (type, refused) = typeAfter(ActorTypeDefinition("Ball", events = shown), ActorTypeDefinition("Ball", events = ahead), *queued)
        return type.events to refused
    }

    private fun typeAfter(shown: BlockTypeDefinition, ahead: BlockTypeDefinition, vararg queued: Invocation<*>): Pair<BlockTypeDefinition, List<Rejection>> {
        lateinit var result: Pair<BlockTypeDefinition, List<Rejection>>
        runTest { result = queuedBehind(shown, ahead, queued.toList()) }
        return result
    }

    private suspend fun TestScope.queuedBehind(shown: BlockTypeDefinition, ahead: BlockTypeDefinition, queued: List<Invocation<*>>): Pair<BlockTypeDefinition, List<Rejection>> {
        val context = commandContext(shown)
        val refused = mutableListOf<Rejection>()
        val executor = CommandExecutor(context, testScope(), onRejected = { refused += it })
        val gate = CompletableDeferred<Unit>()
        executor.dispatch(gatedChange(gate, ahead))
        queued.forEach { assertNull(executor.dispatchIfValid(it)) }
        assertEquals(shown, context.blockTypes!!.get(shown.name), "nothing is made before the change ahead")
        gate.complete(Unit)
        advanceUntilIdle()
        return context.blockTypes!!.get(shown.name)!! to refused
    }

    private fun <I> Invocation<I>.shownWith(shown: List<EventDefinition>, vararg blocks: Int, event: Int = 0) =
        copy(expected = ExpectedPlaces(ActorTypeDefinition("Ball", events = shown), setOf(event), mapOf(event to blocks.toSet())))

    @Test
    fun aRemovalLeavesTheBlocksThatTookThePlacesOfThoseItWasAbout() {
        val shown = listOf(everyFrame(a, b, c))
        val ahead = listOf(everyFrame(new, a, b, c))
        val run = Invocation(ReplaceBlocks, ReplaceBlocks.Input("Ball", 0, index = 1, count = 2)).shownWith(shown, 1, 2)
        assertEquals(ahead to listOf(changedMeanwhile), after(shown, ahead, run))
        val one = Invocation(RemoveBlock, RemoveBlock.Input("Ball", 0, 0)).shownWith(shown, 0)
        assertEquals(ahead to listOf(changedMeanwhile), after(shown, ahead, one))
    }

    @Test
    fun aChangeAfterWhatItIsAboutMakesNoDifference() {
        val shown = listOf(everyFrame(a, b))
        val removal = Invocation(RemoveBlock, RemoveBlock.Input("Ball", 0, 0)).shownWith(shown, 0)
        assertEquals(listOf(everyFrame(b, new)) to emptyList(), after(shown, ahead = listOf(everyFrame(a, b, new)), removal))
    }

    @Test
    fun everythingTypedWhileWaitingIsKept() {
        val shown = listOf(everyFrame(a, b))
        fun typing(text: String) = Invocation(EditBlock, EditBlock.Input("Ball", 0, 1, BlockDefinition.Log(text))).shownWith(shown, 1)
        assertEquals(listOf(everyFrame(a, BlockDefinition.Log("bee"))) to emptyList(), after(shown, shown, typing("be"), typing("bee")))
        assertEquals(listOf(everyFrame(a, BlockDefinition.Log("bee"), new)) to emptyList(), after(shown, listOf(everyFrame(a, b, new)), typing("be"), typing("bee")))
        val moved = listOf(everyFrame(b, a))
        assertEquals(moved to listOf(changedMeanwhile, changedMeanwhile), after(shown, moved, typing("be"), typing("bee")))
    }

    @Test
    fun whatWasTypedIntoCanBeRemovedWhileTheTypingWaits() {
        val shown = listOf(everyFrame(a, b))
        val typing = Invocation(EditBlock, EditBlock.Input("Ball", 0, 1, new)).shownWith(shown, 1)
        val removal = Invocation(RemoveBlock, RemoveBlock.Input("Ball", 0, 1)).shownWith(shown, 1)
        assertEquals(listOf(everyFrame(a)) to emptyList(), after(shown, shown, typing, removal))
    }

    @Test
    fun aChangeOfAnEventIsNotMadeToTheOneThatTookItsPlace() {
        val shown = listOf(key(KeyChoice.A, a), key(KeyChoice("B"), b))
        val ahead = shown.drop(1)
        assertEquals(ahead to listOf(changedMeanwhile), after(shown, ahead, Invocation(RemoveEvent, RemoveEvent.Input("Ball", 0)).shownWith(shown)))
        assertEquals(ahead to listOf(changedMeanwhile), after(shown, ahead, Invocation(AddBlock, AddBlock.Input("Ball", 0, new)).shownWith(shown)))
    }

    @Test
    fun eventsHappeningOnTheSameAreToldApart() {
        val shown = listOf(everyFrame(a), everyFrame(b))
        val ahead = shown.drop(1)
        assertEquals(ahead to listOf(changedMeanwhile), after(shown, ahead, Invocation(RemoveEvent, RemoveEvent.Input("Ball", 0)).shownWith(shown)))
    }

    @Test
    fun anEventChangedWhereItStandsIsStillTheSame() {
        val shown = listOf(key(KeyChoice.A), everyFrame(b))
        val setKey = Invocation(SetEventKey, SetEventKey.Input("Ball", 0, KeyChoice("C"))).shownWith(shown)
        val addBlock = Invocation(AddBlock, AddBlock.Input("Ball", 0, new)).shownWith(shown)
        assertEquals(listOf(key(KeyChoice("C"), new), everyFrame(b)) to emptyList(), after(shown, shown, setKey, addBlock))
    }

    private val score = ScreenTextDefinition("Score")
    private val lives = ScreenTextDefinition("Lives")

    private fun hud(vararg texts: ScreenTextDefinition) = ManagerTypeDefinition("Hud", texts = texts.toList())

    private fun <I> Invocation<I>.shownWith(shown: ManagerTypeDefinition, text: Int) = copy(expected = ExpectedPlaces(shown, texts = setOf(text)))

    @Test
    fun aChangeOfATextIsNotMadeToTheOneThatTookItsPlace() {
        val shown = hud(score, lives)
        val removal = Invocation(RemoveText, RemoveText.Input("Hud", 0)).shownWith(shown, 0)
        val edit = Invocation(EditText, EditText.Input("Hud", 0, ScreenTextDefinition("Points"))).shownWith(shown, 0)
        val refused = Rejection(CommandProblem.CHANGED_MEANWHILE, "Hud")
        assertEquals(hud(lives) to listOf(refused, refused), typeAfter(shown, ahead = hud(lives), edit, removal))
        assertEquals(hud(lives, score) to listOf(refused), typeAfter(shown, ahead = hud(lives, score), removal))
        assertEquals(hud(lives, ScreenTextDefinition("Time")) to emptyList(), typeAfter(shown, ahead = hud(score, lives, ScreenTextDefinition("Time")), removal))
    }

    @Test
    fun everythingTypedIntoATextWhileWaitingIsKept() {
        val shown = hud(score, lives)
        fun typing(text: String) = Invocation(EditText, EditText.Input("Hud", 1, ScreenTextDefinition(text))).shownWith(shown, 1)
        assertEquals(hud(score, ScreenTextDefinition("Life")) to emptyList(), typeAfter(shown, shown, typing("Lif"), typing("Life")))
    }

    @Test
    fun aStateIsNotMovedPastOnesItWasNotShownNextTo() {
        fun ball(vararg states: String) = ActorTypeDefinition("Ball", states = states.toList())
        val shown = ball("idle", "flying", "stuck")
        val move = Invocation(MoveState, MoveState.Input("Ball", "stuck", 1)).copy(expected = ExpectedPlaces(shown, states = setOf(1, 2)))
        assertEquals(ball("new", "idle", "flying", "stuck") to listOf(changedMeanwhile), typeAfter(shown, ahead = ball("new", "idle", "flying", "stuck"), move))
        assertEquals(ball("idle", "stuck", "flying", "new") to emptyList(), typeAfter(shown, ahead = ball("idle", "flying", "stuck", "new"), move))
        assertEquals(ball("idle", "stuck", "soaring") to emptyList(), typeAfter(shown, ahead = ball("idle", "soaring", "stuck"), move))
    }

    @Test
    fun aRedoFindsWhatItsUndoLeftWhateverWasShown() = runTest {
        val shown = listOf(everyFrame(a, b))
        val context = commandContext(ActorTypeDefinition("Ball", events = shown))
        val executor = CommandExecutor(context, testScope())
        executor.dispatch(Invocation(RemoveBlock, RemoveBlock.Input("Ball", 0, 0)).shownWith(shown, 0))
        executor.undo()
        assertNull(executor.history.value.redoable.single().reapply.expected)
        executor.redo()
        assertEquals(listOf(everyFrame(b)), context.blockTypes!!.get("Ball")!!.events)
    }
}
