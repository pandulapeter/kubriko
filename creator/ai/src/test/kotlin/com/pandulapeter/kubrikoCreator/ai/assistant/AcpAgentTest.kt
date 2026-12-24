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

import com.agentclientprotocol.model.AuthMethodId
import com.agentclientprotocol.model.ContentBlock
import com.agentclientprotocol.model.HttpHeader
import com.agentclientprotocol.model.McpServer
import com.agentclientprotocol.model.PermissionOptionKind
import com.agentclientprotocol.model.RequestPermissionOutcome
import com.agentclientprotocol.model.SessionId
import com.agentclientprotocol.model.SessionUpdate
import com.agentclientprotocol.model.StopReason
import com.pandulapeter.kubrikoCreator.testing.IdleTrackingDispatcher
import com.pandulapeter.kubrikoCreator.testing.awaitIdle
import com.pandulapeter.kubrikoCreator.testing.awaitTrue
import com.pandulapeter.kubrikoCreator.testing.blockingTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class AcpAgentTest {
    private val default = IdleTrackingDispatcher(Dispatchers.Default)
    private val io = IdleTrackingDispatcher(Dispatchers.IO)
    private val scope = CoroutineScope(SupervisorJob() + default)
    private val launchers = mutableListOf<FakeAgentLauncher>()
    private val agents = mutableListOf<AcpAgent>()
    private val timeSource = TestTimeSource()
    private val workingDirectory = File("/projects/breakout")

    @AfterTest
    fun tearDown() {
        agents.forEach { it.close() }
        launchers.forEach { it.close() }
        scope.cancel()
    }

    private fun launcher(fakeAgent: () -> FakeAgent = { FakeAgent() }) = FakeAgentLauncher(fakeAgent).also { launchers += it }

    private fun agent(launcher: FakeAgentLauncher, conversationCloseWait: Duration = 2.seconds, initializeTimeout: Duration = TIMEOUT) = AcpAgent(
        command = AgentCommand("fake-agent", listOf("--acp")),
        launcher = launcher,
        clientInfo = AcpAgent.clientInfo("1.2.3"),
        scope = scope,
        ioDispatcher = io,
        timeSource = timeSource,
        conversationCloseWait = conversationCloseWait,
        initializeTimeout = initializeTimeout,
    ).also { agents += it }

    private suspend fun <T> StateFlow<T>.await(predicate: (T) -> Boolean) = withTimeout(TIMEOUT) { first(predicate) }

    /**
     * Waits for [messages] to have caught up with [expected], since they are collected on another thread than the prompt's.
     */
    private suspend fun assertReceived(expected: List<String>, messages: List<String>) {
        awaitTrue { messages.size >= expected.size }
        assertEquals(expected, messages)
    }

    private fun messagesOf(conversation: AgentConversation) = CopyOnWriteArrayList<String>().also { messages ->
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            conversation.updates.collect { update ->
                ((update as? SessionUpdate.AgentMessageChunk)?.content as? ContentBlock.Text)?.let { messages += it.text }
            }
        }
    }

    private fun text(text: String) = listOf(ContentBlock.Text(text))

    @Test
    fun startingInitializesWithProtocolVersion1AndNeitherFileSystemNorTerminal() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher()
        val agent = agent(launcher)
        assertEquals(AgentState.Stopped, agent.state.value)
        val info = agent.start()
        assertEquals(FakeAgent.AGENT_LOGIN, info.authMethods.first().id.value)
        assertEquals(AgentState.Running(info), agent.state.value)
        assertEquals(AgentCommand("fake-agent", listOf("--acp")), launcher.commands.single())
        val clientInfo = launcher.agents.single().clientInfos.single()
        assertEquals(1, clientInfo.protocolVersion)
        assertNull(clientInfo.capabilities.fs)
        assertFalse(clientInfo.capabilities.terminal)
        assertEquals(JsonPrimitive(true), clientInfo.capabilities._meta?.jsonObject?.get("terminal-auth"))
        assertEquals("kubriko-creator", clientInfo.implementation?.name)
        assertEquals("1.2.3", clientInfo.implementation?.version)
        agent.errorOutput.await { it == listOf("Fake agent started.") }
        agent.start()
        assertEquals(1, launcher.commands.size)
    }

    @Test
    fun aPromptStreamsTheAgentsMessagesAndEndsWithItsTurn() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher()
        val mcpServer = McpServer.Http("kubriko-creator", "http://127.0.0.1:7781/mcp/conversations/1", listOf(HttpHeader("Authorization", "Bearer token")))
        val meta = buildJsonObject { put("claudeCode", JsonPrimitive("options")) }
        val conversation = agent(launcher).newConversation(workingDirectory, { listOf(mcpServer) }, { ConversationOpening(meta = meta) })
        val messages = messagesOf(conversation)
        assertEquals(StopReason.END_TURN, conversation.prompt(text("hello")).stopReason)
        assertReceived(listOf("Hi", " there"), messages)
        val parameters = launcher.agents.single().newSessions.single()
        assertEquals(workingDirectory.absolutePath, parameters.cwd)
        assertEquals(listOf<McpServer>(mcpServer), parameters.mcpServers)
        assertEquals(meta, parameters._meta)
    }

    @Test
    fun aPromptsOwnUpdatesReachItsCallerBeforeItReturns() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val agent = agent(launcher())
        val conversation = agent.newConversation(workingDirectory)
        val messages = messagesOf(conversation)
        val received = mutableListOf<String>()
        conversation.prompt(text("hello")) { update, _ -> ((update as? SessionUpdate.AgentMessageChunk)?.content as? ContentBlock.Text)?.let { received += it.text } }
        assertEquals(listOf("Hi", " there"), received)
        conversation.prompt(text("later"))
        assertReceived(listOf(FakeAgent.LATER), messages)
    }

    @Test
    fun permissionRequestsAreRejectedUnlessTheHandlerAllowsThem() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val agent = agent(launcher())
        val rejecting = agent.newConversation(workingDirectory)
        val rejected = messagesOf(rejecting)
        rejecting.prompt(text("edit"))
        assertReceived(listOf("reject"), rejected)
        val allowing = agent.newConversation(
            workingDirectory,
            permissions = { _, options -> RequestPermissionOutcome.Selected(options.first { it.kind == PermissionOptionKind.ALLOW_ONCE }.optionId) },
        )
        val allowed = messagesOf(allowing)
        allowing.prompt(text("edit"))
        assertReceived(listOf("allow"), allowed)
        val cancelling = agent.newConversation(workingDirectory, permissions = { _, _ -> RequestPermissionOutcome.Cancelled })
        val cancelled = messagesOf(cancelling)
        cancelling.prompt(text("edit"))
        assertReceived(listOf("cancelled"), cancelled)
    }

    @Test
    fun cancellingEndsTheTurnAsCancelled() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher()
        val conversation = agent(launcher).newConversation(workingDirectory)
        val response = async { conversation.prompt(text("wait")) }
        awaitTrue { launcher.agents.single().prompts.isNotEmpty() }
        conversation.cancel()
        assertEquals(StopReason.CANCELLED, response.await().stopReason)
    }

    @Test
    fun aStopTheAgentNeverHeardOfIsAskedAgain() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher { FakeAgent(missedStops = 1) }
        val conversation = agent(launcher).newConversation(workingDirectory)
        val response = async { conversation.prompt(text("wait")) }
        awaitTrue { launcher.agents.single().prompts.isNotEmpty() }
        conversation.cancel()
        assertEquals(StopReason.CANCELLED, response.await().stopReason)
        assertEquals(1, launcher.agents.single().turnStops.get())
    }

    @Test
    fun updatesBetweenPromptsReachTheConversation() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val conversation = agent(launcher()).newConversation(workingDirectory)
        val messages = messagesOf(conversation)
        conversation.prompt(text("later"))
        awaitTrue { messages == listOf(FakeAgent.LATER) }
    }

    @Test
    fun aCrashedAgentIsStartedAgainWithItsConversationsLoaded() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher()
        val agent = agent(launcher)
        val conversation = agent.newConversation(workingDirectory)
        val messages = messagesOf(conversation)
        assertFailsWith<Exception> { conversation.prompt(text("crash")) }
        awaitTrue { launcher.agents.size == 2 }
        agent.state.await { it is AgentState.Running }
        conversation.prompt(text("hello"))
        assertEquals(listOf(conversation.id), launcher.agents[1].loadedSessions)
        assertReceived(listOf("Hi", " there"), messages)
        assertFalse(conversation.isLost.value)
        agent.errorOutput.await { it == listOf("Fake agent started.") }
    }

    @Test
    fun aPromptSentRightAfterACrashWaitsForTheAgentToStartAgain() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher { FakeAgent(crashExitDelay = 300.milliseconds) }
        val agent = agent(launcher)
        val conversation = agent.newConversation(workingDirectory)
        val messages = messagesOf(conversation)
        assertFailsWith<Exception> { conversation.prompt(text("crash")) }
        conversation.prompt(text("hello"))
        assertReceived(listOf("Hi", " there"), messages)
        assertEquals(2, launcher.agents.size)
    }

    @Test
    fun anAgentThatKeepsRunningWithoutItsOutputIsStoppedAndStartedAgain() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher { FakeAgent(crashExitDelay = 1.hours) }
        val agent = agent(launcher)
        val conversation = agent.newConversation(workingDirectory)
        val messages = messagesOf(conversation)
        assertFailsWith<Exception> { conversation.prompt(text("crash")) }
        conversation.prompt(text("hello"))
        assertReceived(listOf("Hi", " there"), messages)
        assertEquals(2, launcher.agents.size)
        assertTrue(launcher.channels.first().isStopped)
    }

    @Test
    fun conversationsTheAgentCantLoadAreLost() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher { FakeAgent(supportsLoading = false) }
        val agent = agent(launcher)
        val conversation = agent.newConversation(workingDirectory)
        assertFailsWith<Exception> { conversation.prompt(text("crash")) }
        conversation.isLost.await { it }
        assertFailsWith<ConversationLostException> { conversation.prompt(text("hello")) }
        assertEquals(2, launcher.agents.size)
        assertTrue(launcher.agents[1].loadedSessions.isEmpty())
    }

    @Test
    fun anAgentWithoutConversationsIsntStartedAgainUntilUsed() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher()
        val agent = agent(launcher)
        agent.start()
        launcher.channels.single().crash(1)
        agent.state.await { it == AgentState.Stopped }
        assertEquals(1, launcher.agents.size)
        agent.newConversation(workingDirectory).prompt(text("hello"))
        assertEquals(2, launcher.agents.size)
    }

    @Test
    fun anAgentCrashingRightAfterEachStartFailsUntilUsedAgain() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher()
        val agent = agent(launcher)
        val conversation = agent.newConversation(workingDirectory)
        conversation.prompt(text("hello"))
        repeat(4) { crash ->
            awaitTrue { launcher.agents.size == crash + 1 && agent.state.value is AgentState.Running }
            launcher.channels.last().crash(7)
        }
        val failed = agent.state.await { it is AgentState.Failed }
        assertEquals(7, (failed as AgentState.Failed).exitCode)
        assertEquals(4, launcher.agents.size)
        conversation.prompt(text("hello"))
        assertEquals(5, launcher.agents.size)
        assertEquals(listOf(conversation.id), launcher.agents.last().loadedSessions)
    }

    @Test
    fun anAgentThatRanLongEnoughIsAlwaysStartedAgain() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher()
        val agent = agent(launcher)
        agent.newConversation(workingDirectory)
        repeat(6) { crash ->
            awaitTrue { launcher.agents.size == crash + 1 && agent.state.value is AgentState.Running }
            timeSource += 31.seconds
            launcher.channels.last().crash(1)
        }
        awaitTrue { launcher.agents.size == 7 }
        agent.state.await { it is AgentState.Running }
    }

    @Test
    fun anAgentExitingBeforeItAnswersFailsWithItsExitCodeAndErrors() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher { FakeAgent(exitsAtStart = 2) }
        val agent = agent(launcher)
        val exception = assertFailsWith<AgentStartException> { agent.start() }
        assertEquals(2, exception.exitCode)
        assertIs<AgentState.Failed>(agent.state.value)
        assertEquals(2, (agent.state.value as AgentState.Failed).exitCode)
        assertFailsWith<AgentStartException> { agent.start() }
        assertEquals(2, launcher.agents.size)
    }

    @Test
    fun aProgramThatCantBeStartedFailsWithoutAnExitCode() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher().apply { failingLaunches = 1 }
        val agent = agent(launcher)
        assertNull(assertFailsWith<AgentStartException> { agent.start() }.exitCode)
        assertEquals(AgentState.Failed(null, emptyList()), agent.state.value)
        agent.start()
        assertIs<AgentState.Running>(agent.state.value)
    }

    @Test
    fun cancellingAStartThatHangsStopsTheAgent() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher { FakeAgent(answersInitialize = false) }
        val agent = agent(launcher)
        assertNull(withTimeoutOrNull(200) { agent.start() })
        assertTrue(launcher.channels.single().isStopped)
    }

    @Test
    fun anAgentThatNeverAnswersInitializeFailsAfterTheTimeout() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher { FakeAgent(answersInitialize = false) }
        val agent = agent(launcher, initializeTimeout = 200.milliseconds)
        val exception = assertFailsWith<AgentStartException> { agent.start() }
        assertNull(exception.exitCode)
        assertEquals(FailureReason.AGENT_NOT_ANSWERING, exception.failureReason)
        assertTrue(launcher.channels.single().isStopped)
        assertNull(assertIs<AgentState.Failed>(agent.state.value).exitCode)
    }

    @Test
    fun closingWhileStartingStopsTheProcess() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher { FakeAgent(answersInitialize = false) }
        val agent = agent(launcher, initializeTimeout = 1.hours)
        val starting = async { runCatching { agent.start() } }
        awaitTrue { launcher.agents.singleOrNull()?.clientInfos?.isNotEmpty() == true }
        agent.close()
        assertIs<AgentClosedException>(starting.await().exceptionOrNull())
        assertTrue(launcher.channels.single().isStopped)
        assertEquals(AgentState.Stopped, agent.state.value)
    }

    @Test
    fun cancellingAStartWhileTheProcessLaunchesStopsIt() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher()
        lateinit var starting: Job
        val cancellingLauncher = object : AgentLauncher {
            override fun launch(command: AgentCommand) = launcher.launch(command).also { starting.cancel() }
        }
        val agent = AcpAgent(AgentCommand("fake-agent"), cancellingLauncher, AcpAgent.clientInfo("1.2.3"), scope, io).also { agents += it }
        starting = launch(start = CoroutineStart.LAZY) { agent.start() }
        starting.join()
        assertTrue(launcher.channels.single().isStopped)
    }

    @Test
    fun aClosedConversationCantBeContinued() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val conversation = agent(launcher()).newConversation(workingDirectory)
        conversation.close()
        assertTrue(conversation.isLost.value)
        assertFailsWith<ConversationLostException> { conversation.prompt(text("hello")) }
    }

    @Test
    fun closingTheAgentWhileItStartsStopsItsProcess() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher()
        lateinit var agent: AcpAgent
        val closingLauncher = object : AgentLauncher {
            override fun launch(command: AgentCommand) = launcher.launch(command).also { agent.close() }
        }
        agent = AcpAgent(
            command = AgentCommand("fake-agent", listOf("--acp")),
            launcher = closingLauncher,
            clientInfo = AcpAgent.clientInfo("1.2.3"),
            scope = scope,
            ioDispatcher = Dispatchers.IO,
            timeSource = timeSource,
        ).also { agents += it }
        assertFailsWith<AgentClosedException> { agent.start() }
        assertTrue(launcher.channels.single().isStopped)
        assertEquals(AgentState.Stopped, agent.state.value)
    }

    @Test
    fun closingTheAgentStopsItsProcess() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher()
        val agent = agent(launcher)
        agent.start()
        agent.close()
        assertTrue(launcher.channels.single().isStopped)
        assertEquals(AgentState.Stopped, agent.state.value)
        assertFailsWith<IllegalStateException> { agent.start() }
        awaitIdle(default, io)
        assertEquals(1, launcher.agents.size)
    }

    @Test
    fun theAgentsSignInMethodsAndIdentityAreKept() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher()
        val agent = agent(launcher)
        agent.start()
        val methods = agent.signInMethods.value
        assertEquals(listOf(FakeAgent.AGENT_LOGIN, "terminal-login", "variables"), methods.map { it.id.value })
        assertEquals(FakeAgent.TERMINAL_LOGIN, methods.single { it.id.value == "terminal-login" }.terminal?.program)
        assertNull(agent.authStatus.value)
        launcher.channels.single().pushAuthStatus("account", "Claude Max", "me@example.com")
        assertEquals(AuthStatus(AuthStatus.Kind.ACCOUNT, "Claude Max", email = "me@example.com"), agent.authStatus.await { it != null })
    }

    @Test
    fun agentSignInIsAskedOfTheAgent() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher()
        val agent = agent(launcher)
        agent.authenticate(AuthMethodId(FakeAgent.AGENT_LOGIN))
        assertEquals(listOf(AuthMethodId(FakeAgent.AGENT_LOGIN)), launcher.agents.single().authenticated)
    }

    @Test
    fun anEarlierConversationIsContinuedWithItsHistory() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher()
        val history = mutableListOf<SessionUpdate>()
        val conversation = agent(launcher).resumeConversation(SessionId("earlier"), workingDirectory, onHistory = { history += it })
        assertEquals(listOf(SessionId("earlier")), launcher.agents.single().loadedSessions)
        assertEquals(FakeAgent.message(FakeAgent.HISTORY), history.first())
        assertEquals(StopReason.END_TURN, conversation.prompt(text("hello")).stopReason)
    }

    @Test
    fun anAgentThatCantLoadConversationsCantContinueOne() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        assertFailsWith<ConversationLostException> { agent(launcher { FakeAgent(supportsLoading = false) }).resumeConversation(SessionId("earlier"), workingDirectory) }
    }

    @Test
    fun closingAConversationWhileTheAgentStopsReturnsNormally() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val isClosing = CompletableDeferred<Unit>()
        val launcher = launcher {
            FakeAgent(
                sessionClose = {
                    isClosing.complete(Unit)
                    awaitCancellation()
                },
            )
        }
        val agent = agent(launcher, conversationCloseWait = TIMEOUT)
        val conversation = agent.newConversation(workingDirectory)
        val closing = scope.async { agent.close(conversation) }
        isClosing.await()
        agent.close()
        withTimeout(5.seconds) { closing.await() }
        assertFalse(closing.isCancelled)
    }

    @Test
    fun aConversationTheAgentNeverClosesIsLeftAfterTheWait() = blockingTest(timeout = TIMEOUT, context = EmptyCoroutineContext) {
        val launcher = launcher { FakeAgent(sessionClose = { awaitCancellation() }) }
        val agent = agent(launcher, conversationCloseWait = 200.milliseconds)
        val conversation = agent.newConversation(workingDirectory)
        withTimeout(1.seconds) { agent.close(conversation) }
        assertFalse(launcher.channels.single().isStopped)
        assertIs<AgentState.Running>(agent.state.value)
    }

    private companion object {
        val TIMEOUT = 10.seconds
    }
}
