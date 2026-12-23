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

import com.agentclientprotocol.model.PermissionOption
import com.agentclientprotocol.model.PermissionOptionId
import com.agentclientprotocol.model.PermissionOptionKind
import com.agentclientprotocol.model.RequestPermissionOutcome
import com.agentclientprotocol.model.SessionUpdate
import com.agentclientprotocol.model.ToolCallId
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PermissionRequestsTest {
    private val allow = PermissionOption(PermissionOptionId("allow"), "Allow", PermissionOptionKind.ALLOW_ONCE)

    private fun call(id: String) = SessionUpdate.ToolCallUpdate(ToolCallId(id), title = id)

    private fun PermissionRequests.answerCurrent() = answer(assertNotNull(current.value), allow)

    @Test
    fun requestsAskedTogetherAreAnsweredOneAtATimeInTheirOrder() = runTest {
        val requests = PermissionRequests()
        val first = async { requests.handler.answer(call("first"), listOf(allow)) }
        val second = async { requests.handler.answer(call("second"), listOf(allow)) }
        runCurrent()
        assertEquals(ToolCallId("first"), requests.current.value?.toolCall?.toolCallId)
        requests.answerCurrent()
        runCurrent()
        assertEquals(RequestPermissionOutcome.Selected(allow.optionId), first.await())
        assertEquals(ToolCallId("second"), requests.current.value?.toolCall?.toolCallId)
        requests.answerCurrent()
        assertEquals(RequestPermissionOutcome.Selected(allow.optionId), second.await())
        assertNull(requests.current.value)
    }

    @Test
    fun aSecondAnswerToARequestDoesNotAnswerTheOneAfterIt() = runTest {
        val requests = PermissionRequests()
        val first = async { requests.handler.answer(call("same"), listOf(allow)) }
        val second = async { requests.handler.answer(call("same"), listOf(allow)) }
        runCurrent()
        val answered = assertNotNull(requests.current.value)
        requests.answer(answered, allow)
        runCurrent()
        requests.answer(answered, allow)
        runCurrent()
        assertEquals(RequestPermissionOutcome.Selected(allow.optionId), first.await())
        assertFalse(second.isCompleted)
        requests.answerCurrent()
        assertEquals(RequestPermissionOutcome.Selected(allow.optionId), second.await())
    }

    @Test
    fun cancellingCancelsTheRequestAskedAndThoseWaitingButNotLaterOnes() = runTest {
        val requests = PermissionRequests()
        val asked = List(3) { async { requests.handler.answer(call("$it"), listOf(allow)) } }
        runCurrent()
        requests.cancelAll()
        assertEquals(List(3) { RequestPermissionOutcome.Cancelled }, asked.map { it.await() })
        assertNull(requests.current.value)
        val later = async { requests.handler.answer(call("later"), listOf(allow)) }
        runCurrent()
        requests.answerCurrent()
        assertEquals(RequestPermissionOutcome.Selected(allow.optionId), later.await())
    }
}
