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
import com.agentclientprotocol.model.PlanEntryStatus
import com.agentclientprotocol.model.SessionConfigId
import com.agentclientprotocol.model.SessionConfigOption
import com.agentclientprotocol.model.SessionConfigOptionValue
import com.agentclientprotocol.model.SessionConfigValueId
import com.agentclientprotocol.model.StopReason
import com.agentclientprotocol.model.ToolCallStatus
import com.pandulapeter.kubrikoCreator.commands.AiStepOrigin
import com.pandulapeter.kubrikoCreator.commands.ChangeLog
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.ConversationPlans
import com.pandulapeter.kubrikoCreator.commands.PlanStep
import com.pandulapeter.kubrikoCreator.commands.PlanStepStatus
import com.pandulapeter.kubrikoCreator.commands.UndoneTurn
import com.pandulapeter.kubrikoCreator.testing.blockingTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class AssistantChatTest {
    private val mainThread = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + mainThread)
    private val isSignedIn = AtomicBoolean(true)
    private val launcher = FakeAgentLauncher({ FakeAgent(isSignedIn = isSignedIn) })
    private val agent = AcpAgent(AgentCommand("fake-agent"), launcher, AcpAgent.clientInfo("1.0.0"), scope, Dispatchers.IO)
    private val ended = CopyOnWriteArrayList<AgentConversation>()

    @AfterTest
    fun tearDown() {
        agent.close()
        launcher.close()
        scope.cancel()
        mainThread.close()
    }

    private suspend fun readyChat() = newChat().also { chat -> chat.state.first { it == ChatState.Ready } }

    private val undoneTurns = CopyOnWriteArrayList<Pair<String, Int>>()
    private val keptTurns = CopyOnWriteArrayList<Pair<String, Int>>()
    private val endedTurns = CopyOnWriteArrayList<Triple<String, String?, String?>>()

    private suspend fun newChat(changeLog: ChangeLog? = null, continued: SavedConversation? = null, agent: AcpAgent = this.agent) = withContext(mainThread) {
        AssistantChat(
            parentScope = scope,
            start = { permissions, _ -> agent.newConversation(File("/projects/breakout"), permissions = permissions) },
            end = { conversation ->
                ended += conversation
                conversation.close()
            },
            toolsIdOf = { "tools" },
            onTurnEnded = { turn ->
                endedTurns += Triple(turn.title, turn.lastAnswer, turn.toolsId)
                endedPlans += turn.planAwaitingApproval
            },
            continued = continued,
            readsClaudeFiles = readsClaudeFiles,
            project = object : OpenProjectAccess {
                override suspend fun digest(readsClaudeFiles: Boolean): String? = null

                override fun changeLog(): ChangeLog? = changeLog

                override suspend fun beginTurn(toolsId: String, revision: Int) {
                    turnBeginning?.await()
                }

                override fun noteEdits(toolsId: String, revision: Int, paths: List<String>) {
                    notedEdits += paths
                }

                override fun noteLateWork(toolsId: String, callId: String, paths: List<String>, isOver: Boolean) {
                    lateWork += Triple(callId, paths, isOver)
                }

                override suspend fun rulesUnreadFor(edited: Collection<String>, known: Collection<String>, readsClaudeFiles: Boolean) = if (FakeAgent.WRITTEN_FILE in edited && !readsClaudeFiles) rules - known.toSet() else emptyList()

                override suspend fun newMistakes(toolsId: String, revision: Int, goesOn: Boolean): List<String> {
                    mistakesChecked?.let {
                        isChecking.complete(Unit)
                        it.await()
                    }
                    return mistakes
                }

                override suspend fun endTurn(toolsId: String, revision: Int): List<Int> {
                    endedTurnPrompts += launcher.agents.first().prompts.size
                    turnEdits.forEach { changeLog?.record("edit_files", it, AiStepOrigin(toolsId), isByAi = true) }
                    return turnsForgotten
                }

                override suspend fun undoTurn(toolsId: String, sinceRevision: Int): UndoneTurn? {
                    undoneTurns += toolsId to sinceRevision
                    turnUndoing?.await()
                    return undone
                }

                override fun takeSummary(toolsId: String): String? = null

                override fun planOf(toolsId: String) = plans.of(toolsId)

                override fun keepTurn(toolsId: String, sinceRevision: Int) {
                    keptTurns += toolsId to sinceRevision
                }

                override fun forgetConversation(toolsId: String) {
                    forgottenConversations += toolsId
                    plans.forget(toolsId)
                }
            },
        )
    }

    private var mistakes = emptyList<String>()
    private var rules = emptyList<String>()
    private var readsClaudeFiles = false
    private var turnEdits = emptyList<CommandTarget>()
    private var turnsForgotten = emptyList<Int>()
    private var turnBeginning: CompletableDeferred<Unit>? = null
    private var turnUndoing: CompletableDeferred<Unit>? = null
    private var undone: UndoneTurn? = UndoneTurn(leftFileCount = 0, isRestUndoable = false)
    private var mistakesChecked: CompletableDeferred<Unit>? = null
    private val isChecking = CompletableDeferred<Unit>()
    private val notedEdits = CopyOnWriteArrayList<String>()
    private val lateWork = CopyOnWriteArrayList<Triple<String, List<String>, Boolean>>()

    /**
     * How many prompts the agent had been sent when each turn ended.
     */
    private val endedTurnPrompts = CopyOnWriteArrayList<Int>()
    private val plans = ConversationPlans()
    private val forgottenConversations = CopyOnWriteArrayList<String>()
    private val endedPlans = CopyOnWriteArrayList<List<String>>()

    private suspend fun AssistantChat.sendAndWait(text: String) {
        withContext(mainThread) { send(text) }
        isBusy.first { !it }
    }

    @Test
    fun eachTurnEndsWithTheLastAnswerAndTheToolAddressTheSummaryIsKeptBy() = blockingTest {
        val chat = readyChat()
        chat.sendAndWait("hello")
        val lastAnswer = chat.transcript.value.items.filterIsInstance<TranscriptItem.AgentMessage>().last().text
        assertEquals(listOf<Triple<String, String?, String?>>(Triple("hello", lastAnswer, "tools")), endedTurns)
    }

    @Test
    fun theUsersChangesSinceTheLastTurnAreSummedUpBeforeTheNextMessage() = blockingTest {
        val changeLog = ChangeLog()
        changeLog.record("add_block", CommandTarget.BlockType("Ball"))
        val chat = newChat(changeLog).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("hello")
        changeLog.record("add_block", CommandTarget.BlockType("Ball", 1, 0))
        changeLog.record("add_block", CommandTarget.BlockType("Ball", 1, 1), origin = AiStepOrigin("tools"), isByAi = true)
        chat.sendAndWait("hello")
        chat.sendAndWait("hello")
        val summary = launcher.agents.single().leadingTexts.single()
        assertContains(summary, "add_block at Ball#1.0")
        assertFalse("Ball#1.1" in summary)
        assertEquals(listOf("hello", "hello", "hello"), launcher.agents.single().prompts)
    }

    @Test
    fun aMessageSentWithAModelRunsOnIt() = blockingTest {
        val chat = readyChat()
        withContext(mainThread) { chat.send("model", model = SmallerModel(SessionConfigId(FakeAgent.MODEL), SessionConfigValueId("opus"), "Opus")) }
        chat.isBusy.first { !it }
        assertEquals(TranscriptItem.AgentMessage("opus"), chat.transcript.value.items.last())
        chat.sendAndWait("model")
        assertEquals(TranscriptItem.AgentMessage("opus"), chat.transcript.value.items.last())
    }

    private fun model(value: String) = SmallerModel(SessionConfigId(FakeAgent.MODEL), SessionConfigValueId(value), value)

    private suspend fun AssistantChat.awaitModel(value: String) = withTimeout(10.seconds) {
        configOptions.first { options -> options.filterIsInstance<SessionConfigOption.Select>().any { it.id.value == FakeAgent.MODEL && it.currentValue.value == value } }
    }

    @Test
    fun aRefusedModelTakesTheMessageBackAndOffersThePlanAgain() = blockingTest {
        val chat = readyChat()
        chat.sendAndWait("propose")
        withContext(mainThread) { chat.send("Go ahead", model = model(FakeAgent.REFUSED_MODEL)) }
        chat.isBusy.first { !it }
        assertEquals(FailureReason.MODEL_NOT_SWITCHED, (chat.transcript.value.items.last() as TranscriptItem.Failure).reason)
        assertFalse(chat.transcript.value.items.any { it == TranscriptItem.UserMessage("Go ahead") })
        assertTrue(chat.transcript.value.isPlanAwaitingApproval)
        assertEquals(listOf("propose"), launcher.agents.single().prompts)
    }

    @Test
    fun aModelRefusedForWantOfASignInIsSwitchedToWhenTheMessageIsSentAgain() = blockingTest {
        val chat = readyChat()
        isSignedIn.set(false)
        withContext(mainThread) { chat.send("model", model = model("opus")) }
        chat.isBusy.first { !it }
        assertTrue(chat.transcript.value.needsSignIn)
        isSignedIn.set(true)
        withContext(mainThread) { chat.resendAfterSignIn() }
        chat.isBusy.first { !it }
        assertEquals(TranscriptItem.AgentMessage("opus"), chat.transcript.value.items.last())
    }

    @Test
    fun stoppingWhileTheModelSwitchesStillLearnsWhichModelTheAgentUses() = blockingTest {
        val chat = readyChat()
        withContext(mainThread) { chat.send("model", model = model(FakeAgent.SLOW_MODEL)) }
        while (launcher.agents.single().modelChangesBegun.get() == 0) yield()
        withContext(mainThread) { chat.stop() }
        chat.isBusy.first { !it }
        chat.awaitModel(FakeAgent.SLOW_MODEL)
        assertTrue(launcher.agents.single().prompts.isEmpty())
    }

    @Test
    fun aPlanLaidOutWithCreatorsToolIsShownAsTheAgentsOwnAndForgottenWithTheConversation() = blockingTest {
        val chat = readyChat()
        chat.sendAndWait("hello")
        plans.set("tools", listOf(PlanStep("Add lives", PlanStepStatus.PENDING), PlanStep("Lose a life", PlanStepStatus.PENDING)))
        val transcript = withTimeout(10.seconds) { chat.transcript.first { it.plan.isNotEmpty() } }
        assertEquals(listOf("Add lives", "Lose a life"), transcript.plan.map { it.content })
        assertTrue(transcript.isPlanAwaitingApproval)
        plans.set("tools", listOf(PlanStep("Add lives", PlanStepStatus.COMPLETED), PlanStep("Lose a life", PlanStepStatus.IN_PROGRESS)))
        withTimeout(10.seconds) { chat.transcript.first { it.plan.firstOrNull()?.status == PlanEntryStatus.COMPLETED } }
        withContext(mainThread) { chat.close() }
        assertEquals(listOf("tools"), forgottenConversations)
    }

    @Test
    fun theAnswerStreamsIntoTheTranscript() = blockingTest {
        val chat = readyChat()
        chat.sendAndWait("hello")
        assertEquals(
            listOf(TranscriptItem.UserMessage("hello"), TranscriptItem.AgentMessage("Hi there")),
            chat.transcript.value.items,
        )
    }

    @Test
    fun toolCallsAndPlansShowUp() = blockingTest {
        val chat = readyChat()
        chat.sendAndWait("tool")
        val toolCall = chat.transcript.value.items.filterIsInstance<TranscriptItem.ToolCall>().single()
        assertEquals("read_console", toolCall.creatorToolName)
        assertEquals(ToolCallStatus.COMPLETED, toolCall.status)
        assertEquals("List the Scenes", chat.transcript.value.plan.single().content)
        assertEquals(TranscriptItem.AgentMessage("Done"), chat.transcript.value.items.last())
    }

    @Test
    fun aTurnEndingOnAPlanToApproveKeepsItsStepsWithTheConversation() = blockingTest {
        val chat = readyChat()
        withContext(mainThread) { chat.send("edit") }
        val request = chat.permissionRequest.first { it != null }!!
        plans.set("tools", listOf(PlanStep("Add lives", PlanStepStatus.PENDING)))
        withTimeout(10.seconds) { chat.transcript.first { it.plan.isNotEmpty() } }
        withContext(mainThread) { chat.answer(request, request.options.first()) }
        chat.isBusy.first { !it }
        chat.sendAndWait("hello")
        assertEquals(listOf(listOf("Add lives"), emptyList()), endedPlans)
    }

    @Test
    fun aContinuedConversationOffersThePlanItWaitedOnAgain() = blockingTest {
        val chat = newChat(continued = SavedConversation("/projects/breakout", "claude-acp", "earlier", "Make it harder", updatedAt = 1, planAwaitingApproval = listOf("Add lives", "Lose a life"))).also { chat -> chat.state.first { it == ChatState.Ready } }
        assertEquals(listOf("Add lives", "Lose a life"), chat.transcript.value.plan.map { it.content })
        assertTrue(chat.transcript.value.isPlanAwaitingApproval)
    }

    @Test
    fun permissionRequestsWaitForTheUsersAnswer() = blockingTest {
        val chat = readyChat()
        withContext(mainThread) { chat.send("edit") }
        val request = chat.permissionRequest.first { it != null }!!
        assertEquals("Run a command", request.toolCall.title)
        withContext(mainThread) { chat.answer(request, request.options.first()) }
        chat.isBusy.first { !it }
        assertEquals(TranscriptItem.AgentMessage("allow"), chat.transcript.value.items.last())
        assertEquals(null, chat.permissionRequest.value)
    }

    @Test
    fun stoppingCancelsWhatTheAgentWaitsFor() = blockingTest {
        val chat = readyChat()
        withContext(mainThread) { chat.send("edit") }
        chat.permissionRequest.first { it != null }
        withContext(mainThread) { chat.stop() }
        chat.isBusy.first { !it }
        assertEquals(null, chat.permissionRequest.value)
        assertTrue(TranscriptItem.AgentMessage("allow") !in chat.transcript.value.items)
    }

    @Test
    fun stoppingEndsTheTurn() = blockingTest {
        val chat = readyChat()
        withContext(mainThread) { chat.send("wait") }
        chat.isBusy.first { it }
        withContext(mainThread) { chat.stop() }
        chat.isBusy.first { !it }
        assertEquals(TranscriptItem.TurnEnded(StopReason.CANCELLED), chat.transcript.value.items.last())
    }

    @Test
    fun closingABusyConversationStopsTheAgentsTurn() = blockingTest {
        val chat = readyChat()
        withContext(mainThread) { chat.send("wait") }
        while ("wait" !in launcher.agents.single().prompts) delay(10)
        withContext(mainThread) { chat.close() }
        withTimeout(10.seconds) { while (launcher.agents.single().turnStops.get() == 0) delay(10) }
    }

    @Test
    fun aTurnStoppedBeforeItStartsEndsTheBusyState() = blockingTest {
        val chat = readyChat()
        withContext(mainThread) {
            chat.send("wait")
            chat.stop()
        }
        chat.isBusy.first { !it }
        assertEquals(TranscriptItem.TurnEnded(StopReason.CANCELLED), chat.transcript.value.items.last())
        assertTrue(launcher.agents.single().prompts.isEmpty())
    }

    @Test
    fun aTurnStoppedBeforeItIsSentEndsAsCancelled() = blockingTest {
        val chat = readyChat()
        val context = CompletableDeferred<List<ContentBlock>>()
        withContext(mainThread) { chat.send("wait") { context.await() } }
        withContext(mainThread) { chat.stop() }
        chat.isBusy.first { !it }
        assertEquals(TranscriptItem.TurnEnded(StopReason.CANCELLED), chat.transcript.value.items.last())
    }

    @Test
    fun nothingIsSentWhileATurnRunsOrForBlankText() = blockingTest {
        val chat = readyChat()
        withContext(mainThread) {
            chat.send("  ")
            chat.send("wait")
            chat.send("hello")
        }
        assertEquals(listOf<TranscriptItem>(TranscriptItem.UserMessage("wait")), chat.transcript.value.items)
        withContext(mainThread) { chat.stop() }
        chat.isBusy.first { !it }
    }

    @Test
    fun aConversationThatCouldntStartCanBeTriedAgain() = blockingTest {
        launcher.failingLaunches = 1
        val chat = newChat()
        val failed = chat.state.first { it is ChatState.Failed } as ChatState.Failed
        assertEquals(FailureReason.AGENT_NOT_STARTED, failed.reason)
        withContext(mainThread) { chat.retry() }
        chat.state.first { it == ChatState.Ready }
    }

    @Test
    fun anAgentThatNeverAnswersIsToldApartFromOneThatDidntStart() = blockingTest {
        withSlowAgent(answers = listOf(false), initializeTimeout = 200.milliseconds) { agent ->
            val chat = newChat(agent = agent)
            val failed = chat.state.first { it is ChatState.Failed } as ChatState.Failed
            assertEquals(FailureReason.AGENT_NOT_ANSWERING, failed.reason)
        }
    }

    @Test
    fun aMessageAnAgentStartedAgainNeverAnswersSaysSo() = blockingTest {
        withSlowAgent(answers = listOf(true, false, false), initializeTimeout = 2.seconds) { agent ->
            val chat = newChat(agent = agent)
            chat.state.first { it == ChatState.Ready }
            chat.sendAndWait("crash")
            chat.sendAndWait("hello")
            assertEquals(FailureReason.AGENT_NOT_ANSWERING, (chat.transcript.value.items.last() as TranscriptItem.Failure).reason)
        }
    }

    /**
     * Runs [block] with an agent whose starts answer `initialize` as [answers] say, one each, and always after those.
     */
    private suspend fun withSlowAgent(answers: List<Boolean>, initializeTimeout: Duration, block: suspend (AcpAgent) -> Unit) {
        val remaining = ConcurrentLinkedQueue(answers)
        val launcher = FakeAgentLauncher({ FakeAgent(answersInitialize = remaining.poll() ?: true) })
        val agent = AcpAgent(AgentCommand("fake-agent"), launcher, AcpAgent.clientInfo("1.0.0"), scope, Dispatchers.IO, initializeTimeout = initializeTimeout)
        try {
            block(agent)
        } finally {
            agent.close()
            launcher.close()
        }
    }

    @Test
    fun configOptionsFollowTheAgent() = blockingTest {
        val chat = readyChat()
        val model = chat.configOptions.first { it.isNotEmpty() }.single() as SessionConfigOption.Select
        assertEquals("sonnet", model.currentValue.value)
        withContext(mainThread) { chat.setConfigOption(SessionConfigId(FakeAgent.MODEL), SessionConfigOptionValue.of("opus")) }
        chat.configOptions.first { (it.single() as SessionConfigOption.Select).currentValue.value == "opus" }
    }

    @Test
    fun slashCommandsAnnouncedAtTheStartAreKept() = blockingTest {
        val chat = readyChat()
        assertEquals(FakeAgent.COMPACT, chat.availableCommands.first { it.isNotEmpty() }.single().name)
    }

    @Test
    fun closingEndsTheConversation() = blockingTest {
        val chat = readyChat()
        withContext(mainThread) { chat.close() }
        assertTrue(ended.single().isLost.value)
    }

    @Test
    fun aPromptRefusedForWantOfASignInIsSentAgainAfterSigningIn() = blockingTest {
        isSignedIn.set(false)
        val chat = readyChat()
        chat.sendAndWait("hello")
        assertTrue(chat.transcript.value.needsSignIn)
        assertEquals(TranscriptItem.Failure(FailureReason.AUTH_REQUIRED), chat.transcript.value.items.last())
        isSignedIn.set(true)
        withContext(mainThread) { chat.resendAfterSignIn() }
        chat.isBusy.first { !it }
        assertEquals(listOf(TranscriptItem.UserMessage("hello"), TranscriptItem.AgentMessage("Hi there")), chat.transcript.value.items)
        assertEquals(listOf("hello", "hello"), launcher.agents.single().prompts)
    }

    @Test
    fun anAgentWhoseSignInRanOutMidTurnIsAskedToGoOnRatherThanToStartOver() = blockingTest {
        val changeLog = ChangeLog()
        val chat = newChat(changeLog).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("expire")
        assertTrue(chat.transcript.value.needsSignIn)
        changeLog.record("add_block", CommandTarget.BlockType("Ball"))
        withContext(mainThread) { chat.resendAfterSignIn() }
        chat.isBusy.first { !it }
        assertTrue(chat.transcript.value.needsSignIn, "The user hasn't signed in yet.")
        isSignedIn.set(true)
        withContext(mainThread) { chat.resendAfterSignIn() }
        chat.isBusy.first { !it }
        assertEquals(listOf("expire", GO_ON_AFTER_SIGN_IN, GO_ON_AFTER_SIGN_IN), launcher.agents.single().prompts)
        assertEquals(listOf(TranscriptItem.UserMessage("expire")), chat.transcript.value.items.filterIsInstance<TranscriptItem.UserMessage>())
        assertFalse(chat.transcript.value.needsSignIn)
        assertContains(launcher.agents.single().leadingTexts.last(), "add_block at Ball")
    }

    @Test
    fun anAgentThatStopsMidTurnEndsItWithAFailureAndTheConversationGoesOn() = blockingTest {
        val chat = readyChat()
        chat.sendAndWait("crash")
        assertEquals(TranscriptItem.Failure(FailureReason.AGENT_STOPPED), chat.transcript.value.items.last())
        assertEquals(listOf("tools"), endedTurns.map { it.third }, "A stopped turn isn't saved with what it noted.")
        chat.sendAndWait("hello")
        assertEquals(TranscriptItem.AgentMessage("Hi there"), chat.transcript.value.items.last())
    }

    @Test
    fun aPromptSentAgainAfterSigningInStillSaysWhatTheUserChanged() = blockingTest {
        val changeLog = ChangeLog()
        val chat = newChat(changeLog).also { chat -> chat.state.first { it == ChatState.Ready } }
        changeLog.record("add_block", CommandTarget.BlockType("Ball"))
        isSignedIn.set(false)
        chat.sendAndWait("hello")
        isSignedIn.set(true)
        withContext(mainThread) { chat.resendAfterSignIn() }
        chat.isBusy.first { !it }
        val (refused, sentAgain) = launcher.agents.single().leadingTexts
        assertContains(refused, "add_block at Ball")
        assertEquals(refused, sentAgain)
    }

    @Test
    fun aTurnThatEndsInAnErrorIsKeptOnceTheAgentWorked() = blockingTest {
        val chat = readyChat()
        chat.sendAndWait("fail")
        assertEquals(TranscriptItem.Failure(FailureReason.PROMPT_FAILED, "Usage limit reached"), chat.transcript.value.items.last())
        assertEquals(listOf<Triple<String, String?, String?>>(Triple("fail", "Working", "tools")), endedTurns)
        isSignedIn.set(false)
        chat.sendAndWait("hello")
        assertEquals(1, endedTurns.size, "A prompt refused for want of a sign-in did nothing worth keeping.")
    }

    @Test
    fun aTurnTheAgentDoesntStopIsKeptWhenItsConversationIsClosed() = blockingTest(timeout = 30.seconds) {
        val launcher = FakeAgentLauncher({ FakeAgent(ignoresStop = true) })
        val agent = AcpAgent(AgentCommand("fake-agent"), launcher, AcpAgent.clientInfo("1.0.0"), scope, Dispatchers.IO)
        try {
            val chat = newChat(agent = agent).also { chat -> chat.state.first { it == ChatState.Ready } }
            withContext(mainThread) { chat.send("wait") }
            while ("wait" !in launcher.agents.single().prompts) delay(10)
            withContext(mainThread) { chat.close() }
            assertEquals(listOf("wait"), endedTurns.map { it.first })
        } finally {
            agent.close()
            launcher.close()
        }
    }

    @Test
    fun whatTheUserLooksAtGoesAheadOfTheirMessage() = blockingTest {
        val chat = readyChat()
        withContext(mainThread) { chat.send("hello") { listOf(AttentionChip.Scene("level-1").toContent()) } }
        chat.isBusy.first { !it }
        assertEquals<List<ContentBlock>>(listOf(AttentionChip.Scene("level-1").toContent()), launcher.agents.single().leadingBlocks)
        assertEquals(listOf("hello"), launcher.agents.single().prompts)
    }

    @Test
    fun aMessageSentWhileItsContextIsGatheredIsntLost() = blockingTest {
        val chat = readyChat()
        val context = CompletableDeferred<List<ContentBlock>>()
        withContext(mainThread) {
            chat.send("first") { context.await() }
            assertTrue(chat.isBusy.value)
            chat.send("second")
        }
        assertEquals(listOf(TranscriptItem.UserMessage("first")), chat.transcript.value.items)
        context.complete(emptyList())
        chat.isBusy.first { !it }
        assertEquals(listOf("first"), launcher.agents.single().prompts)
    }

    @Test
    fun stoppingWhileTheContextIsGatheredSendsNothing() = blockingTest {
        val chat = readyChat()
        val context = CompletableDeferred<List<ContentBlock>>()
        withContext(mainThread) { chat.send("first") { context.await() } }
        withContext(mainThread) { chat.stop() }
        chat.isBusy.first { !it }
        assertEquals(listOf(TranscriptItem.UserMessage("first"), TranscriptItem.TurnEnded(StopReason.CANCELLED)), chat.transcript.value.items)
        chat.sendAndWait("second")
        assertEquals(listOf("second"), launcher.agents.single().prompts)
    }

    @Test
    fun theChangesATurnStoppedWhileItsContextIsGatheredDidntSendAreSummedUpNextTime() = blockingTest {
        val changeLog = ChangeLog()
        changeLog.record("add_block", CommandTarget.BlockType("Ball"))
        val chat = newChat(changeLog).also { chat -> chat.state.first { it == ChatState.Ready } }
        changeLog.record("add_block", CommandTarget.BlockType("Ball", 1, 0))
        val context = CompletableDeferred<List<ContentBlock>>()
        withContext(mainThread) { chat.send("first") { context.await() } }
        withContext(mainThread) { chat.stop() }
        chat.isBusy.first { !it }
        chat.sendAndWait("second")
        assertContains(launcher.agents.single().leadingTexts.single(), "add_block at Ball#1.0")
        assertEquals(listOf("second"), launcher.agents.single().prompts)
    }

    @Test
    fun whatATurnChangedIsOfferedToKeepOrUndo() = blockingTest {
        val changeLog = ChangeLog()
        changeLog.record("add_block", null)
        val chat = newChat(changeLog).also { chat -> chat.state.first { it == ChatState.Ready } }
        withContext(mainThread) { chat.send("wait") }
        while ("wait" !in launcher.agents.single().prompts) delay(10)
        changeLog.record("add_block", CommandTarget.BlockType("Ball", 0), origin = AiStepOrigin("tools"), isByAi = true)
        changeLog.record("add_block", CommandTarget.BlockType("Brick", 0), origin = AiStepOrigin("other"), isByAi = true)
        withContext(mainThread) { chat.stop() }
        chat.isBusy.first { !it }
        val changes = chat.transcript.value.items.filterIsInstance<TranscriptItem.TurnChanges>().single()
        assertEquals(listOf<CommandTarget?>(CommandTarget.BlockType("Ball", 0)), changes.changes.map { it.target })
        withContext(mainThread) { chat.undoChanges(changes.sinceRevision) }
        chat.transcript.first { transcript -> transcript.items.any { it is TranscriptItem.TurnReview && it.state == TranscriptItem.TurnReview.State.UNDONE } }
        assertEquals(listOf("tools" to 1), undoneTurns)
    }

    @Test
    fun aKeptTurnIsForgotten() = blockingTest {
        turnEdits = listOf(CommandTarget.File("Notes.kt"))
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("hello")
        val review = chat.transcript.value.items.filterIsInstance<TranscriptItem.TurnReview>().single()
        withContext(mainThread) { chat.keepChanges(review.sinceRevision) }
        assertEquals(listOf("tools" to review.sinceRevision), keptTurns)
    }

    @Test
    fun aTurnIsUndoneOnceHoweverOftenUndoIsChosenAndNeverAfterItWasKept() = blockingTest {
        turnEdits = listOf(CommandTarget.File("Notes.kt"))
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("hello")
        chat.sendAndWait("hello")
        val (first, second) = chat.transcript.value.items.filterIsInstance<TranscriptItem.TurnReview>().map { it.sinceRevision }
        val undoing = CompletableDeferred<Unit>()
        turnUndoing = undoing
        withContext(mainThread) {
            chat.undoChanges(first)
            chat.undoChanges(first)
            chat.keepChanges(second)
            chat.undoChanges(second)
        }
        undoing.complete(Unit)
        chat.transcript.first { transcript -> transcript.items.any { it is TranscriptItem.TurnReview && it.state == TranscriptItem.TurnReview.State.UNDONE } }
        withContext(mainThread) { chat.undoChanges(first) }
        assertEquals(listOf("tools" to first), undoneTurns)
        assertEquals(listOf("tools" to second), keptTurns)
    }

    private fun AssistantChat.reviewStates() = transcript.value.items.filterIsInstance<TranscriptItem.TurnReview>().map { it.state }

    @Test
    fun whatIsLeftOfATurnCanBeUndoneUntilNothingOfItCan() = blockingTest {
        turnEdits = listOf(CommandTarget.File("Notes.kt"))
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("hello")
        val since = chat.transcript.value.items.filterIsInstance<TranscriptItem.TurnReview>().single().sinceRevision
        undone = UndoneTurn(leftFileCount = 2, isRestUndoable = true)
        withContext(mainThread) { chat.undoChanges(since) }
        chat.transcript.first { chat.reviewStates() == listOf(TranscriptItem.TurnReview.State.PARTLY_UNDONE) }
        undone = UndoneTurn(leftFileCount = 1, isRestUndoable = false)
        withContext(mainThread) { chat.keepChanges(since) }
        withContext(mainThread) { chat.undoChanges(since) }
        chat.transcript.first { chat.reviewStates() == listOf(TranscriptItem.TurnReview.State.OTHERS_CHANGES_LEFT) }
        withContext(mainThread) { chat.undoChanges(since) }
        assertEquals(listOf("tools" to since, "tools" to since), undoneTurns)
        assertEquals(emptyList(), keptTurns)
    }

    @Test
    fun aTurnThatWaitsForAChangeToBeWrittenIsStillOffered() = blockingTest {
        turnEdits = listOf(CommandTarget.File("Notes.kt"))
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("hello")
        val since = chat.transcript.value.items.filterIsInstance<TranscriptItem.TurnReview>().single().sinceRevision
        undone = UndoneTurn(leftFileCount = 1, isRestUndoable = true, isWaitingForWrites = true)
        withContext(mainThread) { chat.undoChanges(since) }
        chat.transcript.first { chat.reviewStates() == listOf(TranscriptItem.TurnReview.State.WAITING_FOR_WRITES) }
        undone = UndoneTurn(leftFileCount = 0, isRestUndoable = false)
        withContext(mainThread) { chat.undoChanges(since) }
        chat.transcript.first { chat.reviewStates() == listOf(TranscriptItem.TurnReview.State.UNDONE) }
    }

    @Test
    fun noTurnIsUndoneWhileAnotherRuns() = blockingTest {
        turnEdits = listOf(CommandTarget.File("Notes.kt"))
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("hello")
        val since = chat.transcript.value.items.filterIsInstance<TranscriptItem.TurnReview>().single().sinceRevision
        withContext(mainThread) {
            chat.send("wait")
            chat.undoChanges(since)
        }
        assertEquals(emptyList(), undoneTurns)
        assertEquals(listOf(TranscriptItem.TurnReview.State.OFFERED), chat.reviewStates())
        while ("wait" !in launcher.agents.single().prompts) delay(10)
        withContext(mainThread) { chat.stop() }
        chat.isBusy.first { !it }
        withContext(mainThread) { chat.undoChanges(since) }
        chat.transcript.first { chat.reviewStates().first() == TranscriptItem.TurnReview.State.UNDONE }
        assertEquals(listOf("tools" to since), undoneTurns)
    }

    @Test
    fun aForgottenTurnIsNoLongerOffered() = blockingTest {
        turnEdits = listOf(CommandTarget.File("Notes.kt"))
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("hello")
        val first = chat.transcript.value.items.filterIsInstance<TranscriptItem.TurnReview>().single().sinceRevision
        turnsForgotten = listOf(first)
        chat.sendAndWait("hello")
        val states = chat.transcript.value.items.filterIsInstance<TranscriptItem.TurnReview>().associate { it.sinceRevision to it.state }
        assertEquals(TranscriptItem.TurnReview.State.NOT_UNDONE, states.getValue(first))
        assertEquals(TranscriptItem.TurnReview.State.OFFERED, states.getValue(states.keys.single { it != first }))
        withContext(mainThread) { chat.undoChanges(first) }
        assertEquals(emptyList(), undoneTurns)
    }

    @Test
    fun aTurnThatCanNoLongerBeUndoneSaysSo() = blockingTest {
        turnEdits = listOf(CommandTarget.File("Notes.kt"))
        undone = null
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("hello")
        val review = chat.transcript.value.items.filterIsInstance<TranscriptItem.TurnReview>().single()
        withContext(mainThread) { chat.undoChanges(review.sinceRevision) }
        chat.transcript.first { transcript -> transcript.items.any { it is TranscriptItem.TurnReview && it.state != TranscriptItem.TurnReview.State.OFFERED } }
        assertEquals(TranscriptItem.TurnReview.State.NOT_UNDONE, chat.transcript.value.items.filterIsInstance<TranscriptItem.TurnReview>().single().state)
    }

    @Test
    fun whatAFailedTurnChangedCanBeUndoneToo() = blockingTest {
        turnEdits = listOf(CommandTarget.File("Notes.kt"))
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("crash")
        val items = chat.transcript.value.items
        assertEquals(turnEdits, items.filterIsInstance<TranscriptItem.TurnChanges>().single().changes.map { it.target })
        assertEquals(1, items.count { it is TranscriptItem.TurnReview })
        assertEquals(TranscriptItem.Failure(FailureReason.AGENT_STOPPED), items.last())
    }

    @Test
    fun stoppingWhileTheFilesAreKeptSendsNothing() = blockingTest {
        val changeLog = ChangeLog()
        val beginning = CompletableDeferred<Unit>().also { turnBeginning = it }
        val chat = newChat(changeLog).also { chat -> chat.state.first { it == ChatState.Ready } }
        changeLog.record("add_block", CommandTarget.BlockType("Ball", 1, 0))
        withContext(mainThread) { chat.send("first") }
        withContext(mainThread) { chat.stop() }
        beginning.complete(Unit)
        chat.isBusy.first { !it }
        assertEquals(listOf(TranscriptItem.UserMessage("first"), TranscriptItem.TurnEnded(StopReason.CANCELLED)), chat.transcript.value.items)
        chat.sendAndWait("second")
        assertEquals(listOf("second"), launcher.agents.single().prompts)
        assertContains(launcher.agents.single().leadingTexts.single(), "add_block at Ball#1.0")
    }

    @Test
    fun stoppingWhileTheFilesAreCheckedHandsNoMistakesBack() = blockingTest {
        mistakes = listOf("Ball.json: no")
        val checked = CompletableDeferred<Unit>().also { mistakesChecked = it }
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        withContext(mainThread) { chat.send("hello") }
        isChecking.await()
        withContext(mainThread) { chat.stop() }
        checked.complete(Unit)
        chat.isBusy.first { !it }
        assertEquals(listOf("hello"), launcher.agents.single().prompts)
    }

    @Test
    fun theFilesTheAgentEditsItselfAreNoted() = blockingTest {
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("tool")
        assertEquals(emptyList<String>(), notedEdits)
        chat.sendAndWait("write")
        assertEquals(listOf(FakeAgent.WRITTEN_FILE), notedEdits.distinct())
    }

    @Test
    fun theFilesATaskLeftInTheBackgroundEditsAreNotedToo() = blockingTest {
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("write later")
        fun call() = chat.transcript.value.items.filterIsInstance<TranscriptItem.ToolCall>().singleOrNull()
        withTimeout(10.seconds) { chat.transcript.first { call()?.title == "Edited a file" } }
        chat.sendAndWait("hello")
        awaitLateWork(false, true)
        assertEquals(emptyList<String>(), notedEdits)
        assertEquals(ToolCallStatus.COMPLETED, call()?.status)
    }

    private suspend fun awaitLateWork(vararg isOver: Boolean, paths: List<String> = listOf(FakeAgent.WRITTEN_FILE)) {
        withTimeout(10.seconds) { while (lateWork.size < isOver.size) delay(10) }
        assertEquals(isOver.map { Triple(FakeAgent.LATE_CALL, paths, it) }, lateWork)
    }

    @Test
    fun aCallLeftInTheBackgroundThatSaysItOnlyReadsIsNotedToo() = blockingTest {
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("read later")
        awaitLateWork(false, true, paths = emptyList())
    }

    @Test
    fun aTaskLeftInTheBackgroundThatEndsDuringTheNextTurnIsNoted() = blockingTest {
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("start writing")
        awaitLateWork(false)
        chat.sendAndWait("finish writing")
        awaitLateWork(false, true)
        assertEquals(emptyList<String>(), notedEdits)
        assertEquals(ToolCallStatus.COMPLETED, chat.transcript.value.items.filterIsInstance<TranscriptItem.ToolCall>().single().status)
    }

    @Test
    fun aTaskLeftInTheBackgroundEndsWithTheAgentsProcess() = blockingTest {
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("start writing")
        awaitLateWork(false)
        chat.sendAndWait("hello")
        launcher.channels.single().crash(1)
        awaitLateWork(false, true)
        assertEquals(ToolCallStatus.FAILED, chat.transcript.value.items.filterIsInstance<TranscriptItem.ToolCall>().single().status)
    }

    @Test
    fun mistakesATurnLeftAreHandedBackOnceWithinIt() = blockingTest {
        mistakes = listOf("Ball.json: no", "Bat.json: no")
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("hello")
        val prompts = launcher.agents.single().prompts
        assertEquals(2, prompts.size)
        assertTrue(prompts.last().endsWith("Ball.json: no\nBat.json: no"))
        assertEquals(listOf(2), endedTurnPrompts)
    }

    @Test
    fun theRulesOfAFolderTheAgentChangedAFileInAreHandedToItOnce() = blockingTest {
        rules = listOf("ui/CLAUDE.md")
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("hello")
        assertEquals(1, launcher.agents.single().prompts.size)
        mistakes = listOf("Ball.json: no")
        chat.sendAndWait("write")
        val told = launcher.agents.single().prompts.last()
        assertContains(told, "Ball.json: no\n\n")
        assertTrue(told.endsWith("\nui/CLAUDE.md"), told)
        mistakes = emptyList()
        chat.sendAndWait("write")
        assertEquals("write", launcher.agents.single().prompts.last(), "It knows them now.")
    }

    @Test
    fun anEditThatFailedHasNoRulesToFollow() = blockingTest {
        rules = listOf("ui/CLAUDE.md")
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("fail to write")
        assertEquals(listOf("fail to write"), launcher.agents.single().prompts)
        chat.sendAndWait("write")
        assertTrue(launcher.agents.single().prompts.last().endsWith("\nui/CLAUDE.md"))
    }

    @Test
    fun anAgentThatReadsTheRulesByItselfIsntHandedThem() = blockingTest {
        rules = listOf("ui/CLAUDE.md")
        readsClaudeFiles = true
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        chat.sendAndWait("write")
        assertEquals(listOf("write"), launcher.agents.single().prompts)
    }

    @Test
    fun aStoppedTurnIsLeftAsItIs() = blockingTest {
        mistakes = listOf("Ball.json: no")
        val chat = newChat(ChangeLog()).also { chat -> chat.state.first { it == ChatState.Ready } }
        withContext(mainThread) { chat.send("wait") }
        while ("wait" !in launcher.agents.single().prompts) delay(10)
        withContext(mainThread) { chat.stop() }
        chat.isBusy.first { !it }
        assertEquals(listOf("wait"), launcher.agents.single().prompts)
    }

    @Test
    fun onlyARefusedPromptIsSentAgain() = blockingTest {
        val chat = readyChat()
        chat.sendAndWait("hello")
        withContext(mainThread) { chat.resendAfterSignIn() }
        assertFalse(chat.isBusy.value)
        assertEquals(listOf("hello"), launcher.agents.single().prompts)
    }
}
