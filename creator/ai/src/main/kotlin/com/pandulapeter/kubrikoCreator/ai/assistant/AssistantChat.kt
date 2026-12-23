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

import com.agentclientprotocol.model.AvailableCommand
import com.agentclientprotocol.model.ContentBlock
import com.agentclientprotocol.model.PermissionOption
import com.agentclientprotocol.model.PlanEntry
import com.agentclientprotocol.model.PlanEntryPriority
import com.agentclientprotocol.model.PlanEntryStatus
import com.agentclientprotocol.model.PromptResponse
import com.agentclientprotocol.model.SessionConfigId
import com.agentclientprotocol.model.SessionConfigOption
import com.agentclientprotocol.model.SessionConfigOptionValue
import com.agentclientprotocol.model.SessionUpdate
import com.agentclientprotocol.model.StopReason
import com.pandulapeter.kubrikoCreator.commands.ChangeLog
import com.pandulapeter.kubrikoCreator.commands.PlanStepStatus
import com.pandulapeter.kubrikoCreator.context.ChangesSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

/**
 * One conversation of the assistant panel: the [AgentConversation] it runs on, started right away by [start], and
 * everything the panel shows of it.
 *
 * @param parentScope Where the conversation's work runs: the main thread, which the panel's state is read on.
 * @param start Starts the conversation, or continues an earlier one, handing what came before to its second argument.
 * @param end Ends the conversation [start] started.
 * @param toolsIdOf The ID of the address at which a conversation reaches Kubriko Creator's tools.
 * @param project The project open at the time: its changes, which a prompt sums up for the agent when someone else made
 *   them since its last turn ([ChangesSummary]); reverting what the conversation changed after a revision (Undo); and
 *   the plan the conversation lays out with Kubriko Creator's tool, which is shown as an ACP plan is.
 * @param onTurnEnded Called after each turn with what keeping the conversation needs, so that it can be continued later.
 * @param continued What was kept of the conversation when it is an earlier one, or null for a new one. A plan that waited
 *   to be approved then ([EndedTurn.planAwaitingApproval]) is offered again once it is loaded.
 * @param clock The time, in milliseconds since the epoch.
 * @param firstPrompt What is sent as soon as the conversation is ready, for one started with a request, such as the
 *   writers' room's.
 */
public class AssistantChat(
    parentScope: CoroutineScope,
    private val start: suspend (PermissionHandler, onHistory: suspend (SessionUpdate) -> Unit) -> AgentConversation,
    private val end: suspend (AgentConversation) -> Unit,
    private val toolsIdOf: (AgentConversation) -> String? = { null },
    private val onTurnEnded: suspend (EndedTurn) -> Unit = {},
    private val project: OpenProjectAccess = OpenProjectAccess.None,
    private val continued: SavedConversation? = null,
    private val clock: () -> Long = System::currentTimeMillis,
    firstPrompt: String? = null,
) {
    private val scope = CoroutineScope(parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]))
    private var pendingFirstPrompt = firstPrompt

    /**
     * What the conversation was started with, while the agent hasn't answered it (not sent yet, or refused for want of a
     * sign-in), which a conversation started again in its place sends.
     */
    internal val unansweredFirstPrompt: String? = firstPrompt
        get() = field?.takeIf { _transcript.value.items.none { it is TranscriptItem.AgentMessage } }
    private val _state = MutableStateFlow<ChatState>(ChatState.Starting)
    /**
     * Whether the conversation is starting, ready, or failed.
     */
    public val state: StateFlow<ChatState> = _state.asStateFlow()
    private val _transcript = MutableStateFlow(AssistantTranscript())
    /**
     * What was said in the conversation so far.
     */
    public val transcript: StateFlow<AssistantTranscript> = _transcript.asStateFlow()

    /**
     * What names the conversation: the first thing the user asked in it, or null while they haven't. Unlike the
     * [transcript], it doesn't change with every chunk the agent streams.
     */
    public val title: StateFlow<String?> = _transcript.map { it.title ?: continued?.title }.stateIn(scope, SharingStarted.Eagerly, continued?.title)
    private val _isBusy = MutableStateFlow(false)

    /**
     * Whether a prompt runs, until the agent ends its turn.
     */
    public val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()
    private val permissions = PermissionRequests()

    /**
     * What the agent waits for the user to allow or reject, one request at a time.
     */
    public val permissionRequest: StateFlow<PermissionRequest?> = permissions.current
    private val _availableCommands = MutableStateFlow(emptyList<AvailableCommand>())

    /**
     * The slash commands the agent offers.
     */
    public val availableCommands: StateFlow<List<AvailableCommand>> = _availableCommands.asStateFlow()
    private val _configOptions = MutableStateFlow(emptyList<SessionConfigOption>())

    /**
     * The agent's options for the conversation, such as its model.
     */
    public val configOptions: StateFlow<List<SessionConfigOption>> = _configOptions.asStateFlow()
    private val _conversationId = MutableStateFlow(continued?.id)

    /**
     * The agent's ID of the conversation, which continues it after a restart, once it has started; a continued one has it
     * from the start.
     */
    public val conversationId: StateFlow<String?> = _conversationId.asStateFlow()
    private val _lastMessageAt = MutableStateFlow(continued?.updatedAt ?: clock())

    /**
     * When the user or the agent last said something, in milliseconds since the epoch, which orders the conversations.
     */
    public val lastMessageAt: StateFlow<Long> = _lastMessageAt.asStateFlow()
    private val _isEmpty = MutableStateFlow(continued == null)

    /**
     * Whether nothing has been said in the conversation yet: a new one the user hasn't written in. A continued one never is.
     */
    public val isEmpty: StateFlow<Boolean> = _isEmpty.asStateFlow()
    private val _toolsId = MutableStateFlow<String?>(null)

    /**
     * The ID of the address at which the conversation reaches Kubriko Creator's tools, which the AI steps it makes carry,
     * once it has started.
     */
    public val toolsId: StateFlow<String?> = _toolsId.asStateFlow()

    @Volatile
    private var conversation: AgentConversation? = null
    private var seenRevision = 0
    private var isClosed = false
    private var connecting: Job? = null

    @Volatile
    private var isStopRequested = false
    private var lastContext = emptyList<ContentBlock>()
    private var lastModel: SmallerModel? = null
    private var turnGatheringContext: Job? = null
    private val reviews = TurnReviews(scope, project, _transcript, toolsId)

    init {
        connect()
    }

    /**
     * Gives up starting the conversation, whose agent is still being downloaded; it can be started again.
     */
    internal fun cancelStart() {
        if (_state.value != ChatState.Starting) return
        connecting?.cancel()
        _state.value = ChatState.Failed(FailureReason.DOWNLOAD_CANCELLED)
    }

    /**
     * Starts the conversation again after it failed to start.
     */
    public fun retry() {
        if (_state.value is ChatState.Failed && conversation == null) connect()
    }

    /**
     * Sends [text] to the agent with [context] (what the user is looking at, [AttentionChip], gathered once the turn
     * starts) ahead of it, unless a prompt runs or the conversation isn't ready.
     *
     * @param model A model to switch the conversation to first, so the turn runs on it, as approving a plan with a smaller
     *   one does. If the agent refuses it, [text] is taken back unsent and the plan offered for approval again.
     */
    public fun send(text: String, model: SmallerModel? = null, context: suspend () -> List<ContentBlock> = { emptyList() }) {
        if (_isBusy.value || text.isBlank() || _state.value != ChatState.Ready || conversation == null) return
        _transcript.update { it.withUserMessage(text) }
        _lastMessageAt.value = clock()
        _isEmpty.value = false
        prompt(text, model, context)
    }

    /**
     * Sends the last prompt again if the agent refused it for want of a sign-in, or starts the conversation again if it
     * refused that, now that the user has signed in.
     */
    internal fun resendAfterSignIn() {
        if ((_state.value as? ChatState.Failed)?.reason == FailureReason.AUTH_REQUIRED) return retry()
        if (_isBusy.value || _state.value != ChatState.Ready || !_transcript.value.needsSignIn) return
        val text = _transcript.value.items.filterIsInstance<TranscriptItem.UserMessage>().lastOrNull()?.text ?: return
        _transcript.update { it.withoutLastItem() }
        prompt(text, lastModel) { lastContext }
    }

    private fun prompt(text: String, model: SmallerModel? = null, context: suspend () -> List<ContentBlock>) {
        val conversation = conversation ?: return
        _isBusy.value = true
        isStopRequested = false
        lastModel = model
        val log = project.changeLog()
        val since = seenRevision
        val turnStart = log?.revision
        val turn = scope.launch(start = CoroutineStart.LAZY) {
            var isSent = false
            try {
                if (model != null && !switchTo(conversation, model)) return@launch
                lastContext = context()
                turnGatheringContext = null
                val changes = log?.let { ChangesSummary.of(it, since, _toolsId.value) }
                val content = listOfNotNull(changes?.let(ContentBlock::Text)) + lastContext + ContentBlock.Text(text)
                val response = try {
                    project.trackingTurn(turnStart) {
                        content.sendTo(conversation, turnStart) {
                            isSent = true
                            turnStart?.let { seenRevision = it }
                        }
                    }
                } catch (exception: Exception) {
                    showTurnChanges(log, turnStart)
                    throw exception
                }
                _transcript.update { it.withTurnEnd(response.stopReason) }
                _lastMessageAt.value = clock()
                showTurnChanges(log, turnStart)
                saveTurn(conversation)
            } catch (exception: CancellationException) {
                if (!currentCoroutineContext().isActive) {
                    if (isSent) withContext(NonCancellable) { saveTurn(conversation) }
                    throw exception
                }
                _transcript.update { it.withFailure(FailureReason.AGENT_STOPPED) }
                saveTurn(conversation)
            } catch (_: ConversationLostException) {
                _transcript.update { it.withFailure(FailureReason.CONVERSATION_LOST) }
                _state.value = ChatState.Failed(FailureReason.CONVERSATION_LOST)
            } catch (exception: AgentStartException) {
                val hasWorked = _transcript.value.hasTurnWorked
                _transcript.update { it.withFailure(exception.failureReason, exception.errorOutput.lastOrNull()) }
                if (hasWorked) saveTurn(conversation)
            } catch (exception: Exception) {
                val hasWorked = _transcript.value.hasTurnWorked
                // The agent never saw what the refused prompt told it.
                if (exception.isAuthRequired() && !hasWorked) seenRevision = since
                _transcript.update {
                    if (exception.isAuthRequired()) it.withFailure(FailureReason.AUTH_REQUIRED) else it.withFailure(FailureReason.PROMPT_FAILED, exception.message)
                }
                if (hasWorked) saveTurn(conversation)
            }
        }
        // Not a finally: a turn stopped before its body first runs completes without running one.
        turn.invokeOnCompletion { _isBusy.value = false }
        turnGatheringContext = turn
        turn.start()
    }

    private fun showTurnChanges(log: ChangeLog?, turnStart: Int?) {
        if (log == null || turnStart == null) return
        val toolsId = _toolsId.value
        _transcript.update { transcript -> transcript.withTurnChanges(turnStart, log.since(turnStart).filter { it.step == null && it.origin?.conversationId == toolsId }) }
    }

    private suspend fun List<ContentBlock>.sendTo(conversation: AgentConversation, turnStart: Int?, onSending: () -> Unit = {}) = conversation.prompt(this, onSending) { update, toolCall ->
        _transcript.update { it.withUpdate(update) }
        val edited = toolCall?.editedPaths.orEmpty()
        val toolsId = _toolsId.value
        if (edited.isNotEmpty() && turnStart != null && toolsId != null) project.noteEdits(toolsId, turnStart, edited)
    }

    /**
     * Runs [turn], which begins at [revision], so that it can be undone however it ends. Mistakes it left in the project's
     * files are handed back to the agent once, as part of the turn. A Stop while no prompt runs (the files are kept or checked)
     * keeps the next one from being sent.
     */
    private suspend fun OpenProjectAccess.trackingTurn(revision: Int?, turn: suspend () -> PromptResponse): PromptResponse {
        val toolsId = _toolsId.value
        if (revision == null || toolsId == null) return turn()
        beginTurn(toolsId, revision)
        try {
            if (isStopRequested) return PromptResponse(StopReason.CANCELLED)
            val response = turn()
            val mistakes = if (response.stopReason == StopReason.END_TURN) newMistakes(toolsId, revision) else emptyList()
            val conversation = conversation
            if (mistakes.isEmpty() || conversation == null || isStopRequested) return response
            return listOf(ContentBlock.Text(MISTAKES_LEAD + mistakes.joinToString("\n"))).sendTo(conversation, revision)
        } finally {
            val forgotten = withContext(NonCancellable) { endTurn(toolsId, revision) }
            forgotten.forEach { old -> _transcript.update { it.withTurnReviewState(old, TranscriptItem.TurnReview.State.NOT_UNDONE) } }
        }
    }

    /**
     * Switches [conversation] to [model] ahead of a turn, returning whether it did. A Stop takes effect only once the agent
     * answered (within [MODEL_SWITCH_TIMEOUT_IN_MILLISECONDS]), since the panel would otherwise not know which model the
     * agent went on with. A refusal takes the turn's message back, as if it was never sent, and offers the plan for approval
     * again; one for want of a sign-in, or a lost conversation, is the turn's failure, so signing in sends it again.
     */
    private suspend fun switchTo(conversation: AgentConversation, model: SmallerModel): Boolean {
        try {
            withContext(NonCancellable) {
                withTimeout(MODEL_SWITCH_TIMEOUT_IN_MILLISECONDS) { conversation.setConfigOption(model.option, SessionConfigOptionValue.of(model.value.value)) }
            }
            return true
        } catch (exception: ConversationLostException) {
            throw exception
        } catch (exception: Exception) {
            if (exception.isAuthRequired()) throw exception
            _transcript.update { it.withoutLastItem().withFailure(FailureReason.MODEL_NOT_SWITCHED, exception.message).copy(isPlanNew = true) }
            return false
        }
    }

    /**
     * Hands the turn that ended, however it did, to [onTurnEnded], since a stopped or failed one may have changed and noted
     * things too. A conversation the agent holds nothing of isn't kept, since it couldn't be continued.
     */
    private suspend fun saveTurn(conversation: AgentConversation) {
        if (!conversation.isPrompted) return
        val title = _transcript.value.title ?: return
        val transcript = _transcript.value
        onTurnEnded(
            EndedTurn(
                id = conversation.id.value,
                title = title,
                lastAnswer = transcript.items.filterIsInstance<TranscriptItem.AgentMessage>().lastOrNull()?.text,
                toolsId = _toolsId.value,
                planAwaitingApproval = if (transcript.isPlanFromCreator && transcript.isPlanAwaitingApproval) transcript.plan.map { it.content } else emptyList(),
                messages = KeptMessage.of(transcript.items),
            ),
        )
    }

    /**
     * Keeps what the turn that began at [sinceRevision] changed.
     */
    public fun keepChanges(sinceRevision: Int): Unit = reviews.keep(sinceRevision)

    /**
     * Reverts what the turn that began at [sinceRevision] changed, up to a later change of someone else's, once, while it
     * is offered.
     */
    public fun undoChanges(sinceRevision: Int): Unit = reviews.undo(sinceRevision)

    /**
     * Asks the agent to stop its turn, rejecting what it waits to be allowed.
     */
    public fun stop() {
        permissions.cancelAll()
        val conversation = conversation ?: return
        if (!_isBusy.value) return
        isStopRequested = true
        val turn = turnGatheringContext
        if (turn == null) {
            scope.launch { runIgnoringFailure { conversation.cancel() } }
        } else {
            turnGatheringContext = null
            turn.cancel()
            _transcript.update { it.withTurnEnd(StopReason.CANCELLED) }
        }
    }

    /**
     * Answers the agent's [permissionRequest] with [option].
     */
    public fun answer(option: PermissionOption) {
        permissions.answer(option)
    }

    /**
     * Sets the agent's session option [id] to [value], as the panel's options row offers.
     */
    public fun setConfigOption(id: SessionConfigId, value: SessionConfigOptionValue) {
        val conversation = conversation ?: return
        scope.launch {
            try {
                conversation.setConfigOption(id, value)
            } catch (exception: CancellationException) {
                if (!currentCoroutineContext().isActive) throw exception
                _transcript.update { it.withFailure(FailureReason.AGENT_STOPPED) }
            } catch (exception: Exception) {
                _transcript.update { it.withFailure(FailureReason.PROMPT_FAILED, exception.message) }
            }
        }
    }

    /**
     * Whether a turn the user stopped still runs, until the agent ends it.
     */
    internal val isStopping get() = _isBusy.value && isStopRequested

    /**
     * Waits until no turn runs, and the last one was kept ([onTurnEnded]).
     */
    internal suspend fun awaitTurnEnd() {
        _isBusy.first { !it }
    }

    /**
     * Ends the conversation, asking the agent to stop the turn it runs first and giving it a moment to, so that it changes
     * nothing outside a turn, and the turn is kept with how it ended.
     */
    internal suspend fun close() {
        isClosed = true
        permissions.cancelAll()
        stop()
        withTimeoutOrNull(TURN_STOP_TIMEOUT_IN_MILLISECONDS) { awaitTurnEnd() }
        scope.coroutineContext.job.cancelAndJoin()
        _toolsId.value?.let(project::forgetConversation)
        conversation?.let { end(it) }
        conversation = null
    }

    /**
     * Shows the plan the conversation at [toolsId] lays out with Kubriko Creator's tool as the agent's own plan, for an
     * agent that reports none through ACP.
     */
    private fun followPlan(toolsId: String) {
        scope.launch {
            project.planOf(toolsId).collect { steps ->
                _transcript.update { transcript -> transcript.withCreatorPlan(steps.map { PlanEntry(it.text, PlanEntryPriority.MEDIUM, it.status.toPlanEntryStatus()) }) }
            }
        }
    }

    private fun connect() {
        _state.value = ChatState.Starting
        connecting = scope.launch {
            val started = try {
                start(permissions.handler) { update -> _transcript.update { it.withUpdate(update) } }
            } catch (exception: Exception) {
                currentCoroutineContext().ensureActive()
                // The next try replays the history from its start.
                _transcript.value = AssistantTranscript()
                _state.value = ChatState.Failed.of(exception)
                return@launch
            }
            conversation = started
            _toolsId.value = toolsIdOf(started)
            val planAwaitingApproval = continued?.planAwaitingApproval.orEmpty()
            if (planAwaitingApproval.isNotEmpty() && _transcript.value.plan.isEmpty()) {
                _transcript.update { transcript -> transcript.withCreatorPlan(planAwaitingApproval.map { PlanEntry(it, PlanEntryPriority.MEDIUM, PlanEntryStatus.PENDING) }) }
            }
            _toolsId.value?.let(::followPlan)
            seenRevision = project.changeLog()?.revision ?: 0
            _conversationId.value = started.id.value
            _state.value = ChatState.Ready
            scope.launch(start = CoroutineStart.UNDISPATCHED) { started.currentId.collect { _conversationId.value = it?.value } }
            scope.launch(start = CoroutineStart.UNDISPATCHED) { started.updates.collect { update -> _transcript.update { it.withUpdate(update) } } }
            scope.launch(start = CoroutineStart.UNDISPATCHED) { started.configOptions.collect { _configOptions.value = it } }
            scope.launch(start = CoroutineStart.UNDISPATCHED) { started.availableCommands.collect { _availableCommands.value = it } }
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                started.isLost.collect { isLost -> if (isLost && !isClosed) _state.value = ChatState.Failed(FailureReason.CONVERSATION_LOST) }
            }
            pendingFirstPrompt?.let { prompt ->
                pendingFirstPrompt = null
                send(prompt)
            }
        }
    }
}

/**
 * What the agent is told before the mistakes its turn left.
 */
private const val MISTAKES_LEAD = "Kubriko Creator found mistakes in the files you changed. Fix them, and tell the user only what matters to them:\n"

private const val MODEL_SWITCH_TIMEOUT_IN_MILLISECONDS = 30_000L

/**
 * How long an agent asked to stop its turn may take to end it before the conversation is closed.
 */
internal const val TURN_STOP_TIMEOUT_IN_MILLISECONDS = 5_000L

private fun PlanStepStatus.toPlanEntryStatus() = when (this) {
    PlanStepStatus.PENDING -> PlanEntryStatus.PENDING
    PlanStepStatus.IN_PROGRESS -> PlanEntryStatus.IN_PROGRESS
    PlanStepStatus.COMPLETED -> PlanEntryStatus.COMPLETED
}
