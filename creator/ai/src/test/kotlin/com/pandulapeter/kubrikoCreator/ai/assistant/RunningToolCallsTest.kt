/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import com.agentclientprotocol.model.ContentBlock
import com.agentclientprotocol.model.SessionUpdate
import com.agentclientprotocol.model.ToolCallId
import com.agentclientprotocol.model.ToolCallLocation
import com.agentclientprotocol.model.ToolCallStatus
import com.agentclientprotocol.model.ToolKind
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

class RunningToolCallsTest {
    private val calls = RunningToolCalls()
    private val id = ToolCallId("call-1")

    @Test
    fun aQuestionGetsWhatTheAgentSaidAboutItsCallBefore() {
        calls.follow(SessionUpdate.ToolCall(id, "Write notes.txt", kind = ToolKind.EDIT, status = ToolCallStatus.PENDING))
        calls.follow(SessionUpdate.ToolCallUpdate(id, locations = listOf(ToolCallLocation("notes.txt"))))
        val question = calls.complete(SessionUpdate.ToolCallUpdate(id, title = "Write?"))
        assertEquals("Write?", question.title)
        assertEquals(ToolKind.EDIT, question.kind)
        assertEquals(listOf("notes.txt"), question.locations?.map { it.path })
    }

    @Test
    fun aQuestionGetsTheInputTheAgentSaidItsCallHas() {
        val input = JsonPrimitive("notes.txt")
        calls.follow(SessionUpdate.ToolCall(id, "mcp__files__delete", rawInput = input))
        calls.follow(SessionUpdate.ToolCallUpdate(id, status = ToolCallStatus.IN_PROGRESS))
        assertEquals(input, calls.complete(SessionUpdate.ToolCallUpdate(id)).rawInput)
    }

    @Test
    fun aCallThatEndedIsForgotten() {
        calls.follow(SessionUpdate.ToolCall(id, "Write notes.txt", kind = ToolKind.EDIT, status = ToolCallStatus.PENDING))
        calls.follow(SessionUpdate.ToolCallUpdate(id, status = ToolCallStatus.COMPLETED))
        assertEquals(null, calls.complete(SessionUpdate.ToolCallUpdate(id)).kind)
    }

    @Test
    fun anUpdateThatDoesNotSayHowItsCallGoesStartsNoneAgain() {
        calls.follow(SessionUpdate.ToolCall(id, "Write notes.txt", kind = ToolKind.EDIT))
        calls.follow(SessionUpdate.ToolCallUpdate(id, title = "Write them"))
        assertEquals(setOf(id), calls.ids)
        calls.follow(SessionUpdate.ToolCallUpdate(id, status = ToolCallStatus.COMPLETED))
        assertEquals("Wrote them", calls.follow(SessionUpdate.ToolCallUpdate(id, title = "Wrote them"))?.title)
        assertEquals(emptySet(), calls.ids)
    }

    @Test
    fun theCallsOfATurnThatIsOverAreForgottenThoughTheyNeverEnded() {
        val earlier = ToolCallId("call-0")
        calls.follow(SessionUpdate.ToolCall(earlier, "Run the tests", kind = ToolKind.EXECUTE, status = ToolCallStatus.IN_PROGRESS))
        val earlierCalls = calls.ids
        calls.follow(SessionUpdate.ToolCall(id, "Write notes.txt", kind = ToolKind.EDIT, status = ToolCallStatus.IN_PROGRESS))
        calls.forgetAllBut(earlierCalls)
        assertEquals(null, calls.complete(SessionUpdate.ToolCallUpdate(id)).kind)
        assertEquals(ToolKind.EXECUTE, calls.complete(SessionUpdate.ToolCallUpdate(earlier)).kind)
    }

    @Test
    fun followingACallReturnsAllThatIsKnownOfIt() {
        calls.follow(SessionUpdate.ToolCall(id, "Write notes.txt", kind = ToolKind.EDIT, status = ToolCallStatus.PENDING, locations = listOf(ToolCallLocation("notes.txt"))))
        val ended = calls.follow(SessionUpdate.ToolCallUpdate(id, status = ToolCallStatus.COMPLETED))
        assertEquals(listOf("notes.txt"), ended?.editedPaths)
        assertEquals(null, calls.follow(SessionUpdate.AgentMessageChunk(ContentBlock.Text("Done."))))
    }
}
