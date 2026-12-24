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

import com.agentclientprotocol.model.SessionId
import com.agentclientprotocol.model.SessionUpdate
import com.agentclientprotocol.model.StopReason
import com.agentclientprotocol.protocol.JsonRpcException
import com.agentclientprotocol.rpc.JsonRpcErrorCode
import com.pandulapeter.kubrikoCreator.testing.blockingTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * What a conversation goes through when its agent's process ends, hangs, or refuses to open it.
 */
class SessionLifecycleTest {
    private val mainThread = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + mainThread)
    private val nextAgents = ConcurrentLinkedQueue<FakeAgent>()
    private val launcher = FakeAgentLauncher({ nextAgents.poll() ?: FakeAgent() })
    private val agents = mutableListOf<AcpAgent>()

    @AfterTest
    fun tearDown() {
        agents.forEach(AcpAgent::close)
        launcher.close()
        scope.cancel()
        mainThread.close()
    }

    private fun agent(sessionTimeout: Duration = 1.hours) =
        AcpAgent(AgentCommand("fake-agent"), launcher, AcpAgent.clientInfo("1.0.0"), scope, Dispatchers.IO, sessionTimeout = sessionTimeout).also { agents += it }

    private suspend fun AcpAgent.chat() = chatOf { permissions, _ -> newConversation(File("/projects/breakout"), permissions = permissions) }

    private suspend fun AcpAgent.continuedChat() = chatOf { permissions, onHistory ->
        resumeConversation(SessionId("earlier"), File("/projects/breakout"), permissions = permissions, onHistory = onHistory)
    }

    private suspend fun chatOf(start: suspend (PermissionHandler, suspend (SessionUpdate) -> Unit) -> AgentConversation) = withContext(mainThread) {
        AssistantChat(parentScope = scope, start = start, end = { it.close() })
    }

    private suspend fun AssistantChat.awaitReady() = apply { state.first { it == ChatState.Ready } }

    private suspend fun AssistantChat.awaitFailure() = state.first { it is ChatState.Failed } as ChatState.Failed

    private suspend fun AssistantChat.sendAndWait(text: String) {
        withContext(mainThread) { send(text) }
        isBusy.first { !it }
    }

    private suspend fun AssistantChat.tryAgain() = withContext(mainThread) { retry() }

    private suspend fun awaitTrue(condition: () -> Boolean) {
        while (!condition()) delay(10)
    }

    private fun refusing(code: JsonRpcErrorCode): suspend FakeAgentChannel.(SessionId) -> Unit = { throw JsonRpcException(code.code, "Refused") }

    @Test
    fun anAgentExitingWhileAConversationStartsFailsItAndItCanBeTriedAgain() = blockingTest {
        nextAgents += FakeAgent(
            onNewSession = {
                writeError("Out of memory.")
                crash(9)
                awaitCancellation()
            },
        )
        val chat = agent().chat()
        assertEquals(ChatState.Failed(FailureReason.AGENT_NOT_STARTED, listOf("Fake agent started.", "Out of memory.")), chat.awaitFailure())
        chat.tryAgain()
        chat.awaitReady().sendAndWait("hello")
        assertEquals(TranscriptItem.AgentMessage("Hi there"), chat.transcript.value.items.last())
    }

    @Test
    fun anAgentExitingWhileAConversationIsContinuedFailsItAndItCanBeTriedAgain() = blockingTest {
        nextAgents += FakeAgent(
            onLoadSession = {
                crash(9)
                awaitCancellation()
            },
        )
        val chat = agent().continuedChat()
        assertEquals(FailureReason.AGENT_NOT_STARTED, chat.awaitFailure().reason)
        chat.tryAgain()
        chat.awaitReady()
        assertEquals(listOf<TranscriptItem>(TranscriptItem.AgentMessage(FakeAgent.HISTORY)), chat.transcript.value.items)
    }

    @Test
    fun aConversationTheAgentNeverStartsFailsAfterTheTimeoutAndCanBeTriedAgain() = blockingTest {
        val isAnswering = AtomicBoolean(false)
        nextAgents += FakeAgent(onNewSession = { if (!isAnswering.get()) awaitCancellation() })
        val chat = agent(sessionTimeout = 200.milliseconds).chat()
        assertEquals(FailureReason.AGENT_NOT_ANSWERING, chat.awaitFailure().reason)
        isAnswering.set(true)
        chat.tryAgain()
        chat.awaitReady()
        assertEquals(1, launcher.agents.size)
    }

    @Test
    fun aLoadGivenUpOnEndsBeforeTheConversationIsLoadedAgain() = blockingTest {
        val gate = CompletableDeferred<Unit>()
        val events = ConcurrentLinkedQueue<String>()
        nextAgents += FakeAgent(
            onLoadSession = {
                events += "begun"
                gate.await()
                events += "answered"
            },
        )
        val chat = agent(sessionTimeout = 1.seconds).continuedChat()
        assertEquals(FailureReason.AGENT_NOT_ANSWERING, chat.awaitFailure().reason)
        gate.complete(Unit)
        chat.tryAgain()
        chat.awaitReady()
        assertEquals(listOf("begun", "answered", "begun", "answered"), events.toList())
        assertEquals(listOf<TranscriptItem>(TranscriptItem.AgentMessage(FakeAgent.HISTORY)), chat.transcript.value.items)
    }

    @Test
    fun aLoadTheAgentNeverAnswersDoesntKeepTheConversationFromBeingLoadedAgain() = blockingTest {
        val loads = AtomicInteger()
        nextAgents += FakeAgent(onLoadSession = { if (loads.incrementAndGet() == 1) awaitCancellation() })
        val chat = agent(sessionTimeout = 500.milliseconds).continuedChat()
        assertEquals(FailureReason.AGENT_NOT_ANSWERING, chat.awaitFailure().reason)
        chat.tryAgain()
        chat.awaitReady()
        assertEquals(2, loads.get())
        assertEquals(1, launcher.agents.size)
    }

    @Test
    fun aConversationNeverPromptedGoesOnWhenItsAgentRestartsWithoutBeingAbleToLoadIt() = blockingTest {
        repeat(2) { nextAgents += FakeAgent(supportsLoading = false) }
        val chat = agent().chat().awaitReady()
        val id = chat.conversationId.value
        launcher.channels.single().crash(1)
        chat.conversationId.first { it != id }
        assertEquals(ChatState.Ready, chat.state.value)
        assertNotEquals(id, chat.conversationId.value)
        chat.sendAndWait("hello")
        assertEquals(TranscriptItem.AgentMessage("Hi there"), chat.transcript.value.items.last())
        assertEquals(listOf("hello"), launcher.agents.last().prompts)
    }

    @Test
    fun aConversationWhoseOnlyPromptWasRefusedForWantOfASignInIsStartedAnewToo() = blockingTest {
        val isSignedIn = AtomicBoolean(false)
        repeat(2) { nextAgents += FakeAgent(supportsLoading = false, isSignedIn = isSignedIn) }
        val chat = agent().chat().awaitReady()
        chat.sendAndWait("hello")
        assertTrue(chat.transcript.value.needsSignIn)
        val id = chat.conversationId.value
        launcher.channels.single().crash(1)
        combine(chat.conversationId, chat.state) { newId, state -> newId != id || state is ChatState.Failed }.first { it }
        isSignedIn.set(true)
        withContext(mainThread) { chat.resendAfterSignIn() }
        chat.isBusy.first { !it }
        assertEquals(TranscriptItem.AgentMessage("Hi there"), chat.transcript.value.items.last())
    }

    @Test
    fun aPromptedConversationTheAgentNoLongerHasIsLost() = blockingTest {
        nextAgents += FakeAgent()
        nextAgents += FakeAgent(onLoadSession = refusing(JsonRpcErrorCode.RESOURCE_NOT_FOUND))
        val chat = agent().chat().awaitReady()
        chat.sendAndWait("hello")
        launcher.channels.single().crash(1)
        assertEquals(FailureReason.CONVERSATION_LOST, chat.awaitFailure().reason)
    }

    @Test
    fun aConversationTheAgentHangsOnAfterARestartHoldsUpNoOtherAndCanBeClosed() = blockingTest {
        val agent = agent()
        val hanging = agent.chat().awaitReady()
        val other = agent.chat().awaitReady()
        hanging.sendAndWait("hello")
        other.sendAndWait("hello")
        val hangingId = hanging.conversationId.value
        val loads = ConcurrentLinkedQueue<Unit>()
        val restarted = FakeAgent(
            onLoadSession = { id ->
                loads += Unit
                if (id.value == hangingId) awaitCancellation()
            },
        )
        nextAgents += restarted
        launcher.channels.single().crash(1)
        awaitTrue { loads.size == 2 }
        other.sendAndWait("tool")
        assertEquals(TranscriptItem.AgentMessage("Done"), other.transcript.value.items.last())
        agent.chat().awaitReady()
        withContext(mainThread) { hanging.send("hello") }
        withContext(mainThread) { hanging.close() }
        assertEquals(listOf("tool"), restarted.prompts)
    }

    @Test
    fun stoppingWhileTheAgentReconnectsSendsNothing() = blockingTest {
        val chat = agent().chat().awaitReady()
        chat.sendAndWait("hello")
        val isLoading = CompletableDeferred<Unit>()
        val gate = CompletableDeferred<Unit>()
        val restarted = FakeAgent(
            onLoadSession = {
                isLoading.complete(Unit)
                gate.await()
            },
        )
        nextAgents += restarted
        launcher.channels.single().crash(1)
        isLoading.await()
        withContext(mainThread) { chat.send("wait") }
        withContext(mainThread) { chat.stop() }
        chat.isBusy.first { !it }
        assertEquals(TranscriptItem.TurnEnded(StopReason.CANCELLED), chat.transcript.value.items.last())
        gate.complete(Unit)
        chat.sendAndWait("tool")
        assertEquals(listOf("tool"), restarted.prompts)
    }

    @Test
    fun aSavedConversationRefusedForWantOfASignInIsContinuedOnceSignedIn() = blockingTest {
        val isSignedIn = AtomicBoolean(false)
        nextAgents += FakeAgent(onLoadSession = { if (!isSignedIn.get()) throw JsonRpcException(JsonRpcErrorCode.AUTH_REQUIRED.code, "Authentication required") })
        val chat = agent().continuedChat()
        assertEquals(FailureReason.AUTH_REQUIRED, chat.awaitFailure().reason)
        isSignedIn.set(true)
        withContext(mainThread) { chat.resendAfterSignIn() }
        chat.awaitReady()
    }

    @Test
    fun aSavedConversationThatFailsToLoadCanBeTriedAgainUnlessTheAgentDoesntHaveIt() = blockingTest {
        nextAgents += FakeAgent(onLoadSession = refusing(JsonRpcErrorCode.INTERNAL_ERROR))
        assertEquals(ChatState.Failed(FailureReason.PROMPT_FAILED, listOf("Refused")), agent().continuedChat().awaitFailure())
        nextAgents += FakeAgent(onLoadSession = refusing(JsonRpcErrorCode.RESOURCE_NOT_FOUND))
        assertEquals(FailureReason.CONVERSATION_LOST, agent().continuedChat().awaitFailure().reason)
        nextAgents += FakeAgent(supportsLoading = false)
        assertEquals(FailureReason.CONVERSATION_LOST, agent().continuedChat().awaitFailure().reason)
    }

    @Test
    fun theHistoryReplayedBeforeAFailureIsntShownTwiceOnceTriedAgain() = blockingTest {
        var hasFailed = false
        val agent = agent()
        val chat = chatOf { permissions, onHistory ->
            if (!hasFailed) {
                hasFailed = true
                onHistory(FakeAgent.message("Half"))
                error("Offline")
            }
            agent.resumeConversation(SessionId("earlier"), File("/projects/breakout"), permissions = permissions, onHistory = onHistory)
        }
        chat.awaitFailure()
        assertEquals(emptyList(), chat.transcript.value.items)
        chat.tryAgain()
        chat.awaitReady()
        assertEquals(listOf<TranscriptItem>(TranscriptItem.AgentMessage(FakeAgent.HISTORY)), chat.transcript.value.items)
    }
}
