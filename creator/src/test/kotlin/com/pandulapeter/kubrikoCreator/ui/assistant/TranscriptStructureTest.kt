/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.assistant

import com.agentclientprotocol.model.StopReason
import com.agentclientprotocol.model.ToolCallId
import com.agentclientprotocol.model.ToolCallStatus
import com.pandulapeter.kubrikoCreator.ai.assistant.TranscriptItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

class TranscriptStructureTest {
    private fun call(id: String, status: ToolCallStatus? = ToolCallStatus.IN_PROGRESS) = TranscriptItem.ToolCall(ToolCallId(id), "Read", status = status)

    private val turn = listOf(
        TranscriptItem.UserMessage("Add a coin."),
        TranscriptItem.Thought("A coin needs a sprite."),
        call("a"),
        TranscriptItem.AgentMessage("Looking"),
        call("b"),
        TranscriptItem.AgentMessage("Do"),
    )

    @Test
    fun everyItemHasAKeyOfItsOwnThatItKeepsAsTheTranscriptGrows() {
        var keys = emptyList<TranscriptKey>()
        turn.indices.forEach { last ->
            val grown = transcriptKeysOf(turn.take(last + 1), keys)
            assertEquals(keys, grown.take(keys.size))
            assertEquals(grown.size, grown.toSet().size)
            keys = grown
        }
        assertEquals(TranscriptKey(TranscriptItemKind.AGENT_MESSAGE, 1), keys.last())
        assertEquals(keys, transcriptKeysOf(turn))
    }

    @Test
    fun aMessageStreamingInKeepsTheVeryKeysAndToolCalls() {
        val keys = transcriptKeysOf(turn)
        val toolCalls = toolCallsOf(turn)
        val streamed = turn.dropLast(1) + TranscriptItem.AgentMessage("Done.")
        assertSame(keys, transcriptKeysOf(streamed, keys))
        assertSame(toolCalls, toolCallsOf(streamed, toolCalls))
        assertEquals(listOf(call("a"), call("b")), toolCalls)
    }

    @Test
    fun aTurnsChangesSlippedInBeforeItsAnswerLeaveEveryItemItsKey() {
        val keys = transcriptKeysOf(turn)
        val reviewed = turn.dropLast(1) + TranscriptItem.TurnChanges(3, emptyList()) + turn.last() + TranscriptItem.TurnReview(3)
        val reviewedKeys = transcriptKeysOf(reviewed, keys)
        assertEquals(keys.dropLast(1), reviewedKeys.take(5))
        assertEquals(keys.last(), reviewedKeys[6])
        assertEquals(reviewedKeys.size, reviewedKeys.toSet().size)
        assertEquals(reviewedKeys, transcriptKeysOf(reviewed))
    }

    @Test
    fun aTranscriptThatLostItsEndOrChangedAnItemsKindIsKeyedAgain() {
        val keys = transcriptKeysOf(turn)
        assertEquals(keys.dropLast(2), transcriptKeysOf(turn.dropLast(2), keys))
        val replaced = turn.dropLast(1) + TranscriptItem.TurnEnded(StopReason.CANCELLED)
        assertEquals(keys.dropLast(1) + TranscriptKey(TranscriptItemKind.TURN_ENDED, 0), transcriptKeysOf(replaced, keys))
    }

    @Test
    fun aCallThatChangedOrJoinedGivesNewToolCalls() {
        val toolCalls = toolCallsOf(turn)
        val finished = turn.map { if (it == call("a")) call("a", ToolCallStatus.COMPLETED) else it }
        val finishedCalls = toolCallsOf(finished, toolCalls)
        assertNotSame(toolCalls, finishedCalls)
        assertEquals(listOf(call("a", ToolCallStatus.COMPLETED), call("b")), finishedCalls)
        assertEquals(listOf(call("a"), call("b"), call("c")), toolCallsOf(turn + call("c"), toolCalls))
        assertEquals(listOf(call("a")), toolCallsOf(turn.take(3), toolCalls))
        assertEquals(emptyList(), toolCallsOf(turn.take(2), toolCalls))
    }

    @Test
    fun theListLeavesKeepAndUndoOutOnlyWhileTheyAreOff() {
        val reviewed = turn + TranscriptItem.TurnReview(3)
        assertSame(reviewed, shownItemsOf(reviewed, isTurnReviewShown = true))
        assertEquals(turn, shownItemsOf(reviewed, isTurnReviewShown = false))
        assertSame(turn, shownItemsOf(turn, isTurnReviewShown = false))
    }

    @Test
    fun whatBecameOfEachTurnIsKnownWhetherOrNotItsReviewIsShown() {
        val states = turnReviewStatesOf(turn + TranscriptItem.TurnReview(3) + turn + TranscriptItem.TurnReview(9, TranscriptItem.TurnReview.State.UNDONE))
        assertEquals(mapOf(3 to TranscriptItem.TurnReview.State.OFFERED, 9 to TranscriptItem.TurnReview.State.UNDONE), states)
        val streamed = listOf(TranscriptItem.TurnReview(3), TranscriptItem.TurnReview(9, TranscriptItem.TurnReview.State.UNDONE), TranscriptItem.AgentMessage("Do"))
        assertSame(states, turnReviewStatesOf(streamed, states))
        val undone = listOf(TranscriptItem.TurnReview(3, TranscriptItem.TurnReview.State.PARTLY_UNDONE), streamed[1])
        assertEquals(TranscriptItem.TurnReview.State.PARTLY_UNDONE, turnReviewStatesOf(undone, states)[3])
        assertEquals(mapOf(3 to TranscriptItem.TurnReview.State.OFFERED), turnReviewStatesOf(streamed.take(1), states))
        assertEquals(emptyMap(), turnReviewStatesOf(turn, states))
    }
}
