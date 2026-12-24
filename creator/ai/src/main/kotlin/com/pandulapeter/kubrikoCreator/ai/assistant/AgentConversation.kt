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

import com.agentclientprotocol.client.ClientSession
import com.agentclientprotocol.common.ClientSessionOperations
import com.agentclientprotocol.common.Event
import com.agentclientprotocol.common.SessionCreationParameters
import com.agentclientprotocol.common.SessionEvent
import com.agentclientprotocol.model.AvailableCommand
import com.agentclientprotocol.model.ContentBlock
import com.agentclientprotocol.model.PermissionOption
import com.agentclientprotocol.model.PromptResponse
import com.agentclientprotocol.model.RequestPermissionResponse
import com.agentclientprotocol.model.SessionConfigId
import com.agentclientprotocol.model.SessionConfigOption
import com.agentclientprotocol.model.SessionConfigOptionValue
import com.agentclientprotocol.model.SessionId
import com.agentclientprotocol.model.SessionUpdate
import com.agentclientprotocol.model.StopReason
import com.agentclientprotocol.model.ToolCallStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonElement
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * One conversation (an ACP session) with an [AcpAgent]. It outlives the agent's process: after a crash the agent
 * loads it again where it can, and otherwise it is lost. One that was never prompted has nothing to lose, and agents
 * may not know it any more, so it is started anew.
 *
 * @param earlierId The agent's ID of the conversation when an earlier run of the agent started it, or null for a new one.
 * @param openingTimeout How long the agent has to start or load the conversation.
 */
public class AgentConversation internal constructor(
    earlierId: SessionId?,
    internal val parameters: SessionCreationParameters,
    private val agent: AcpAgent,
    private val permissions: PermissionHandler,
    private val openingTimeout: Duration,
    @Volatile private var firstPromptLead: String? = null,
) {
    private val _currentId = MutableStateFlow(earlierId)

    /**
     * The agent's ID of the conversation, null until it started. It changes when the conversation is started anew.
     */
    internal val currentId = _currentId.asStateFlow()
    internal val id: SessionId get() = checkNotNull(currentId.value) { "The conversation hasn't started." }

    /**
     * Whether the agent was sent a prompt it didn't refuse for want of a sign-in, so that it holds something to continue.
     */
    @Volatile
    internal var isPrompted = earlierId != null
        private set
    private val _updates = MutableSharedFlow<SessionUpdate>(extraBufferCapacity = UPDATE_BUFFER_SIZE)

    /**
     * What the agent reports: its messages, thoughts, tool calls, and plans, between prompts and from prompts that take no
     * `onUpdate` of their own. A tool call that began here is followed here to its end, also while a prompt runs, and has
     * failed once the agent's process ended. The history an agent replays when the conversation is loaded again after a
     * crash is left out, since it was reported already.
     */
    internal val updates = _updates.asSharedFlow()
    private val _availableCommands = MutableStateFlow(emptyList<AvailableCommand>())

    /**
     * The slash commands the agent offers, which it may announce as soon as the conversation starts, before anything
     * collects [updates].
     */
    internal val availableCommands = _availableCommands.asStateFlow()
    private val _isLost = MutableStateFlow(false)

    /**
     * Whether the agent restarted without being able to load this conversation again, which then can't be continued.
     */
    internal val isLost = _isLost.asStateFlow()

    private val session = MutableStateFlow<ClientSession?>(null)
    private val toolCalls = RunningToolCalls()

    /**
     * The options the agent offers for the conversation (its model, mode, or effort), with their current values.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    internal val configOptions: Flow<List<SessionConfigOption>> = session.flatMapLatest { it?.configOptions ?: flowOf(emptyList()) }

    /**
     * Held while the conversation is opened, so that it is opened once by whoever comes first.
     */
    private val opening = Mutex()

    /**
     * What [cancel] ends while a prompt waits for the conversation to be opened, guarded by the conversation's monitor.
     */
    private var waitingForSession: Job? = null
    private var isStoppedWhileWaiting = false

    /**
     * What tells the prompt that runs from the next one, or null while none does.
     */
    private val runningPrompt = MutableStateFlow<Any?>(null)

    /**
     * Takes what the agent sends once it is asked to open the conversation: the history it replays goes to [onHistory],
     * until [isReplayOver], and everything after it to [updates]. Once it [isGivenUp], nothing does.
     */
    private inner class Operations(private val onHistory: (suspend (SessionUpdate) -> Unit)? = null) : ClientSessionOperations {
        @Volatile
        var isReplayOver = false

        @Volatile
        var isGivenUp = false

        override suspend fun requestPermissions(
            toolCall: SessionUpdate.ToolCallUpdate,
            permissions: List<PermissionOption>,
            _meta: JsonElement?,
        ): RequestPermissionResponse = RequestPermissionResponse(this@AgentConversation.permissions.answer(toolCalls.complete(toolCall), permissions))

        override suspend fun notify(event: SessionEvent) {
            val notification = (event as? SessionEvent.Update)?.update ?: return
            if (isGivenUp) return
            note(notification)
            if (onHistory != null && !isReplayOver) return onHistory(notification)
            toolCalls.follow(notification)
            _updates.emit(notification)
        }
    }

    /**
     * Sends [content] and suspends until the agent has finished its turn, starting the agent first if it isn't running.
     * Cancelling the calling coroutine abandons the turn without telling the agent; [cancel] stops it.
     *
     * @param onSending Called right before [content] is sent, which it never is if [cancel] comes first.
     * @param onUpdate Takes what the agent reports during the turn, in order and before this returns, in place of [updates],
     *   each with all that is known of the tool call it is about, if it is about one. A call that ran before the turn isn't
     *   the turn's, so what is said of it stays in [updates].
     * @throws ConversationLostException If the conversation was lost.
     * @throws AgentStartException If the agent couldn't be started, or couldn't open the conversation again.
     */
    internal suspend fun prompt(
        content: List<ContentBlock>,
        onSending: () -> Unit = {},
        onUpdate: (suspend (SessionUpdate, SessionUpdate.ToolCallUpdate?) -> Unit)? = null,
    ): PromptResponse {
        val running = Any()
        runningPrompt.value = running
        try {
            return promptAgent(content, onSending, onUpdate)
        } finally {
            runningPrompt.compareAndSet(running, null)
        }
    }

    private suspend fun promptAgent(
        content: List<ContentBlock>,
        onSending: () -> Unit,
        onUpdate: (suspend (SessionUpdate, SessionUpdate.ToolCallUpdate?) -> Unit)?,
    ): PromptResponse {
        val session = sessionUnlessStopped() ?: return PromptResponse(StopReason.CANCELLED)
        var response: PromptResponse? = null
        val lead = firstPromptLead
        val wasPrompted = isPrompted
        val earlierCalls = toolCalls.ids
        var hasAnswered = false
        isPrompted = true
        onSending()
        try {
            session.prompt(listOfNotNull(lead?.let(ContentBlock::Text)) + content).collect { event ->
                if (event !is Event.SessionUpdateEvent || event.update.isOfTurn) {
                    firstPromptLead = null
                    hasAnswered = true
                }
                when (event) {
                    is Event.SessionUpdateEvent -> {
                        note(event.update)
                        val toolCall = toolCalls.follow(event.update)
                        if (onUpdate == null || (toolCall != null && toolCall.toolCallId in earlierCalls)) _updates.emit(event.update) else onUpdate(event.update, toolCall)
                    }
                    is Event.PromptResponseEvent -> response = event.response
                }
            }
        } catch (exception: Exception) {
            if (!hasAnswered && exception.isAuthRequired()) isPrompted = wasPrompted
            throw exception
        } finally {
            toolCalls.forgetAllBut(earlierCalls)
        }
        return checkNotNull(response) { "The agent ended the prompt without a response." }
    }

    /**
     * The conversation's session, or null if [cancel] came while the agent was being started or the conversation opened.
     */
    private suspend fun sessionUnlessStopped(): ClientSession? = coroutineScope {
        val waiting = async(start = CoroutineStart.LAZY) { agent.sessionOf(this@AgentConversation) }
        synchronized(this@AgentConversation) {
            isStoppedWhileWaiting = false
            waitingForSession = waiting
        }
        val session = try {
            waiting.await()
        } catch (_: CancellationException) {
            currentCoroutineContext().ensureActive()
            null
        } finally {
            synchronized(this@AgentConversation) { waitingForSession = null }
        }
        session?.takeUnless { synchronized(this@AgentConversation) { isStoppedWhileWaiting } }
    }

    /**
     * Asks the agent to stop its current turn, which then ends with [StopReason.CANCELLED], as a prompt still waiting for
     * the conversation to be opened does at once. An agent drops a request that reaches it before the prompt it was sent
     * right after, so it is asked again until the turn ends, for which this waits, up to [MOST_STOP_REQUESTS] times.
     */
    internal suspend fun cancel() {
        val running = runningPrompt.value
        val waiting = synchronized(this) { waitingForSession?.also { isStoppedWhileWaiting = true } }
        if (waiting != null) return waiting.cancel()
        repeat(MOST_STOP_REQUESTS) {
            session.value?.cancel()
            if (running == null) return
            withTimeoutOrNull(STOP_REQUEST_INTERVAL) { runningPrompt.first { it !== running } }
            if (runningPrompt.value !== running) return
        }
    }

    /**
     * Changes one of the [configOptions].
     *
     * @throws ConversationLostException If the conversation was lost.
     */
    internal suspend fun setConfigOption(id: SessionConfigId, value: SessionConfigOptionValue) {
        agent.sessionOf(this).setConfigOption(id, value)
    }

    /**
     * Ends the conversation. The agent forgets it if it can.
     */
    public suspend fun close(): Unit = agent.close(this)

    /**
     * Reports the tool calls that still ran when the agent's process ended as failed, which the agent no longer can.
     */
    internal suspend fun onProcessEnded() {
        toolCalls.ids.forEach { id ->
            val update = SessionUpdate.ToolCallUpdate(id, status = ToolCallStatus.FAILED)
            toolCalls.follow(update)
            _updates.emit(update)
        }
    }

    private fun note(update: SessionUpdate) {
        if (update is SessionUpdate.AvailableCommandsUpdate) _availableCommands.value = update.availableCommands
    }

    internal fun currentSession() = session.value

    /**
     * The conversation's session with the agent's process behind [connection], opened there first unless it is already:
     * started, or loaded once the conversation [isPrompted], handing what the agent replays meanwhile (the
     * conversation's history) to [onHistory] rather than [updates].
     *
     * @throws ConversationLostException If the conversation was lost or closed, or the agent can't load it.
     * @throws AgentStartException If the process ended meanwhile, or didn't answer in time.
     */
    internal suspend fun sessionOn(connection: AgentConnection, onHistory: suspend (SessionUpdate) -> Unit = {}): ClientSession = opening.withLock {
        if (isLost.value) throw ConversationLostException()
        session.value?.takeIf { it.client === connection.client }?.let { return it }
        val opened = if (isPrompted) load(connection, onHistory) else connection.opening(openingTimeout) { connection.client.newSession(parameters) { _, _ -> Operations() } }
        if (!attach(opened)) {
            if (connection.canCloseSessions) withTimeoutOrNull(openingTimeout) { runIgnoringFailure { opened.close() } }
            throw ConversationLostException()
        }
        opened
    }

    private suspend fun load(connection: AgentConnection, onHistory: suspend (SessionUpdate) -> Unit): ClientSession {
        if (!connection.info.capabilities.loadSession) throw lost()
        val operations = Operations(onHistory)
        try {
            return connection.load(id, openingTimeout) {
                connection.client.loadSession(id, parameters, operations).also { operations.isReplayOver = true }
            }
        } catch (exception: Exception) {
            operations.isGivenUp = true
            throw if (exception.isNotFound()) lost() else exception
        }
    }

    private fun lost(): ConversationLostException {
        markLost()
        return ConversationLostException()
    }

    /**
     * Makes [opened] the conversation's session, returning whether it still takes one.
     */
    private fun attach(opened: ClientSession): Boolean = synchronized(this) {
        if (isLost.value) return false
        _currentId.value = opened.sessionId
        session.value = opened
        true
    }

    internal fun markLost(): Unit = synchronized(this) {
        session.value = null
        _isLost.value = true
    }

    private companion object {
        const val UPDATE_BUFFER_SIZE = 256
        const val MOST_STOP_REQUESTS = 30
        val STOP_REQUEST_INTERVAL = 1.seconds
    }
}

/**
 * Whether this is the agent working on a prompt, unlike what it may say of the conversation at any time (the commands and
 * options it offers, for one), also while it is about to refuse the prompt.
 */
private val SessionUpdate.isOfTurn
    get() = when (this) {
        is SessionUpdate.AgentMessageChunk,
        is SessionUpdate.AgentThoughtChunk,
        is SessionUpdate.ToolCall,
        is SessionUpdate.ToolCallUpdate,
        is SessionUpdate.PlanUpdate,
        -> true
        else -> false
    }
