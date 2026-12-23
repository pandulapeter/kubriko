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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.agentclientprotocol.model.PlanEntry
import com.pandulapeter.kubrikoCreator.ai.assistant.AgentChoice
import com.pandulapeter.kubrikoCreator.ai.assistant.AgentDownload
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantChat
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantPanelModel
import com.pandulapeter.kubrikoCreator.ai.assistant.AttentionChip
import com.pandulapeter.kubrikoCreator.ai.assistant.ChatState
import com.pandulapeter.kubrikoCreator.ai.assistant.ConversationMatch
import com.pandulapeter.kubrikoCreator.ai.assistant.FailureReason
import com.pandulapeter.kubrikoCreator.ai.assistant.PermissionRequest
import com.pandulapeter.kubrikoCreator.commands.AiStep
import com.pandulapeter.kubrikoCreator.commands.UserQuestions
import com.pandulapeter.kubrikoCreator.ui.LocalAiActivitySettings
import kotlinx.coroutines.launch
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.assistant_empty
import kubriko.creator.generated.resources.assistant_note
import kubriko.creator.generated.resources.assistant_note_untested
import kubriko.creator.generated.resources.assistant_question_late_answer
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

/**
 * The in-app assistant: conversations about the open project with the agent chosen, which works through the same
 * commands as the editor.
 *
 * @param aiSteps The open project's AI steps, which the tool call cards tie into.
 * @param onShowStep Goes to what a step worked on, in the editor.
 * @param attention What the user is looking at, offered with the next message.
 * @param captureScreenshot Takes the picture an [AttentionChip.Screenshot] sends.
 * @param questions The questions waiting for an answer, which the conversation that asked shows.
 * @param onAnswer Answers a question.
 * @param drafts What is being written in each conversation, which whoever outlasts the panel keeps.
 * @param search The search of the saved conversations, kept the same way.
 */
@Composable
internal fun AssistantPanel(
    model: AssistantPanelModel,
    aiSteps: List<AiStep>,
    onShowStep: (AiStep) -> Unit,
    modifier: Modifier = Modifier,
    attention: List<AttentionChip> = emptyList(),
    captureScreenshot: suspend (AttentionChip.Screenshot) -> ByteArray? = { null },
    forms: AssistantForms = rememberAssistantForms(),
    questions: List<UserQuestions.Question> = emptyList(),
    onAnswer: (id: Long, answer: String) -> Unit = { _, _ -> },
    drafts: AssistantDrafts = remember { AssistantDrafts() },
    search: ConversationSearchState = remember { ConversationSearchState() },
) {
    val agent by model.agent.collectAsState()
    CompositionLocalProvider(LocalAgent provides agent) {
        AssistantPanelContent(
            model = model,
            forms = forms,
            aiSteps = aiSteps,
            onShowStep = onShowStep,
            attention = attention,
            captureScreenshot = captureScreenshot,
            modifier = modifier,
            questions = questions,
            onAnswer = onAnswer,
            drafts = drafts,
            search = search,
        )
    }
}

@Composable
private fun AssistantPanelContent(
    model: AssistantPanelModel,
    forms: AssistantForms,
    aiSteps: List<AiStep>,
    onShowStep: (AiStep) -> Unit,
    attention: List<AttentionChip>,
    captureScreenshot: suspend (AttentionChip.Screenshot) -> ByteArray?,
    modifier: Modifier = Modifier,
    questions: List<UserQuestions.Question>,
    onAnswer: (id: Long, answer: String) -> Unit,
    drafts: AssistantDrafts,
    search: ConversationSearchState,
) = Column(
    modifier = modifier,
) {
    val chats by model.chats.collectAsState()
    val chat by model.currentChat.collectAsState()
    val signInMethods by model.signInMethods.collectAsState()
    val hasApiKey by model.hasApiKey.collectAsState()
    LaunchedEffect(Unit) { model.findConfigurations() }
    // The agent chosen in Creator settings ends the conversations without starting a new one while the panel may be hidden.
    LaunchedEffect(chat == null) { if (model.currentChat.value == null) model.newChat() }
    ConversationBar(
        canDelete = chat?.isEmpty?.collectAsState()?.value == false,
        onDelete = { chat?.let(model::delete) },
        onSearch = search::open,
    ) { modifier ->
        ConversationMenu(
            modifier = modifier,
            chats = chats,
            current = chat,
            savedConversations = model.savedConversations.collectAsState().value,
            onSelected = model::select,
            onResume = model::resume,
        )
    }
    if (forms.isEnteringCustomAgent) {
        CustomAgentForm(
            initialCommand = model.customAgentCommand,
            onSave = { command ->
                forms.isEnteringCustomAgent = false
                model.selectAgent(AgentChoice.Custom(command))
            },
            onCancel = { forms.isEnteringCustomAgent = false },
        )
    }
    HorizontalDivider()
    val session by model.signIn.collectAsState()
    val needsSignIn by model.needsSignIn.collectAsState()
    val hasApiKeyFailed by model.apiKeyFailed.collectAsState()
    // The search lies over the conversation rather than replacing it, which keeps what is typed and where it is read.
    Box(
        modifier = Modifier.weight(1f),
    ) {
        chat?.let { current ->
            ChatContent(
                modifier = Modifier.fillMaxSize(),
                chat = current,
                draft = drafts.of(current),
                download = model.download.collectAsState().value,
                onCancelDownload = model::cancelDownload,
                attention = attention,
                onAttentionSent = drafts::forgetProblem,
                captureScreenshot = captureScreenshot,
                onInstallNode = model::installNode.takeIf { model.canInstallNode },
                nodeInstallFailure = model.nodeInstallFailure.collectAsState().value,
                isBilledToApiKey = hasApiKey,
                onOpenLog = model.agentLogOpening(),
                aiSteps = aiSteps,
                onShowStep = onShowStep,
                questions = questions,
                onAnswer = onAnswer,
                jumpTo = search.jump?.takeIf { it.conversation.id == current.conversationId.collectAsState().value },
                onJumped = search::onJumped,
                onStartNew = {
                    model.newChat()
                    model.currentChat.value !== current
                },
            ) { isPromptRefused ->
                AssistantSignInArea(
                    session = session,
                    isEnteringApiKey = forms.isEnteringApiKey,
                    needsSignIn = needsSignIn || isPromptRefused,
                    methods = signInMethods,
                    canKeepApiKey = model.canKeepApiKey,
                    hasApiKeyFailed = hasApiKeyFailed,
                    onSignIn = model::signIn,
                    onCloseSignIn = model::closeSignIn,
                    onUseApiKey = { forms.isEnteringApiKey = true },
                    onSaveApiKey = { key -> model.setApiKey(key) { forms.isEnteringApiKey = false } },
                    onCancelApiKey = { forms.isEnteringApiKey = false },
                    variablesForm = model.variablesForm.collectAsState().value,
                    hasVariablesFailed = model.variablesFailed.collectAsState().value,
                    onSaveVariables = model::setVariables,
                    onCancelVariables = model::closeVariablesForm,
                    systemTerminal = rememberSystemTerminalOffer(model),
                )
            }
        }
        ConversationSearchOf(model = model, search = search, modifier = Modifier.fillMaxSize())
    }
}

/**
 * The search of the project's conversations while [search] has it open, in place of the conversation, and the
 * conversation of another agent it opened, read from what was kept of it.
 */
@Composable
private fun ConversationSearchOf(
    model: AssistantPanelModel,
    search: ConversationSearchState,
    modifier: Modifier,
) {
    val shownId = model.currentChat.collectAsState().value?.conversationId?.collectAsState()?.value
    LaunchedEffect(shownId, search.jump) { search.onConversationShown(shownId) }
    if (search.isOpen) {
        ConversationSearchView(
            modifier = modifier
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
            query = search.query,
            onQueryChange = { search.query = it },
            search = model::searchConversations,
            onChosen = { match -> search.choose(match.copy(isHeldByAnotherAgent = match.conversation.agentId != model.agent.value.id)) { model.resume(it.conversation) } },
            agentId = model.agent.collectAsState().value.id,
            onClose = search::close,
        )
    }
    search.reading?.let { match ->
        KeptConversationDialog(match = match, readMessages = { model.keptMessagesOf(match.conversation) }, onDismiss = search::stopReading)
    }
}

/**
 * Why the conversation failed, over it, while nothing is being downloaded ([isShown]) and it has nothing to show yet, or
 * lost what it had: a conversation that was lost can't be tried again.
 */
@Composable
private fun ChatFailure(
    state: ChatState,
    isShown: Boolean,
    hasTranscript: Boolean,
    onTryAgain: () -> Unit,
    onOpenLog: (() -> Unit)?,
    onInstallNode: (() -> Unit)?,
    nodeInstallFailure: String?,
) {
    val failed = (state as? ChatState.Failed)?.takeIf { isShown && (!hasTranscript || it.reason == FailureReason.CONVERSATION_LOST) } ?: return
    AssistantFailure(
        modifier = Modifier.fillMaxSize(),
        state = failed,
        onTryAgain = onTryAgain.takeIf { failed.reason != FailureReason.CONVERSATION_LOST },
        onOpenLog = onOpenLog,
        onInstallNode = onInstallNode,
        nodeInstallFailure = nodeInstallFailure,
    )
}

@Composable
private fun ChatContent(
    chat: AssistantChat,
    draft: TextFieldState,
    onInstallNode: (() -> Unit)?,
    nodeInstallFailure: String?,
    attention: List<AttentionChip>,
    onAttentionSent: () -> Unit,
    captureScreenshot: suspend (AttentionChip.Screenshot) -> ByteArray?,
    download: AgentDownload?,
    onCancelDownload: () -> Unit,
    isBilledToApiKey: Boolean,
    onOpenLog: (() -> Unit)?,
    aiSteps: List<AiStep>,
    onShowStep: (AiStep) -> Unit,
    questions: List<UserQuestions.Question>,
    onAnswer: (id: Long, answer: String) -> Unit,
    jumpTo: ConversationMatch?,
    onJumped: () -> Unit,
    onStartNew: () -> Boolean,
    modifier: Modifier = Modifier,
    signInArea: @Composable (isPromptRefused: Boolean) -> Unit,
) = Column(
    modifier = modifier,
) {
    val state by chat.state.collectAsState()
    val transcript by remember(chat) { chat.transcript.throttled(TRANSCRIPT_PERIOD) }.collectAsState(chat.transcript.value)
    val isBusy by chat.isBusy.collectAsState()
    val permissionRequest by chat.permissionRequest.collectAsState()
    val toolsId by chat.toolsId.collectAsState()
    val toolCalls = rememberReusing(transcript.items, emptyList(), ::toolCallsOf)
    val steps = remember(toolCalls, aiSteps, toolsId) { aiStepsOf(toolCalls, aiSteps, toolsId) }
    val transcriptQuestions = remember(toolCalls, questions, toolsId) { questionsOf(toolCalls, questions, toolsId) }
    val waitingQuestions = remember(transcriptQuestions, toolCalls, isBusy) { transcriptQuestions.waitingQuestions(toolCalls, isBusy) }
    val waitingQuestion = waitingQuestions.lastOrNull()
    val answering = rememberCoroutineScope()
    val answers = remember(chat) { AnswerGuard() }
    val composerFocus = remember { FocusRequester() }
    Box(
        modifier = Modifier.weight(1f).fillMaxWidth(),
    ) {
        when {
            transcript.items.isNotEmpty() || transcriptQuestions.trailing.isNotEmpty() -> AssistantTranscriptList(
                modifier = Modifier.fillMaxSize(),
                items = transcript.items,
                isBusy = isBusy,
                steps = steps,
                onShowStep = onShowStep,
                isTurnReviewShown = LocalAiActivitySettings.current.isTurnReviewShown,
                onKeepChanges = chat::keepChanges,
                onUndoChanges = chat::undoChanges,
                questions = transcriptQuestions,
                canSendMessage = state == ChatState.Ready && !isBusy,
                composerQuestionId = waitingQuestion?.id,
                onAnswer = { question, answer, isLate ->
                    answers.answer("question ${question.id}") {
                        onAnswer(question.id, answer)
                        if (isLate) answering.launch { chat.send(getString(Res.string.assistant_question_late_answer, question.text, answer)) }
                    }
                },
                runRequests = rememberRunRequests(toolsId, answers),
                jumpTo = jumpTo?.takeIf { state == ChatState.Ready },
                onJumped = onJumped,
            )
            state is ChatState.Ready -> Hint(draft, composerFocus)
            state is ChatState.Starting || download != null -> AssistantStarting(download, onCancelDownload)
        }
        ChatFailure(
            state = state,
            isShown = download == null,
            hasTranscript = transcript.items.isNotEmpty(),
            onTryAgain = chat::retry,
            onOpenLog = onOpenLog,
            onInstallNode = onInstallNode,
            nodeInstallFailure = nodeInstallFailure,
        )
    }
    ChatPlan(transcript.plan, rememberPlanApproval(chat, state, isBusy, isAnyQuestionOpen = transcriptQuestions.isAnyOpen))
    signInArea(transcript.needsSignIn || (state as? ChatState.Failed)?.reason == FailureReason.AUTH_REQUIRED)
    permissionRequest?.let { ChatPermission(chat, it, answers) }
    var toggled by remember(chat) { mutableStateOf(emptySet<String>()) }
    AttentionLine(
        chips = attention,
        toggled = toggled,
        onToggle = { chip -> toggled = if (chip.key in toggled) toggled - chip.key else toggled + chip.key },
    )
    ConversationUsageLine(
        usage = transcript.usage,
        isBilledToApiKey = isBilledToApiKey,
    )
    LeavingConversation(chat, isBusy, waitingQuestions, onAnswer, onStartNew)
    HorizontalDivider()
    AssistantComposer(
        commands = chat.availableCommands.collectAsState().value,
        isEnabled = state == ChatState.Ready,
        isBusy = isBusy,
        isAnswering = waitingQuestion != null,
        state = draft,
        focus = composerFocus,
        onSend = { text ->
            // The transcript lags behind the questions, so only one still asked takes the answer.
            val question = waitingQuestion?.takeIf { waiting -> questions.any { it.id == waiting.id } }
            when {
                question != null -> true.also { onAnswer(question.id, text) }
                chat.isBusy.value -> false
                else -> true.also {
                    val chips = attention.filter { it.isSentWith(toggled) }
                    chat.send(text) { AttentionChip.contentOf(chips, captureScreenshot) }
                    onAttentionSent()
                }
            }
        },
        onStop = chat::stop,
    )
}

/**
 * What the agent of [chat] asks to be allowed, whose card starts over for the next request.
 */
@Composable
private fun ChatPermission(
    chat: AssistantChat,
    request: PermissionRequest,
    answers: AnswerGuard,
) = key(request.id) {
    PermissionCard(
        request = request,
        onAnswer = { option -> answers.answer("permission ${request.id}") { chat.answer(request, option) } },
    )
}

/**
 * Offers a new conversation in place of [chat], leaving the [waitingQuestions] of its turn unanswered.
 */
@Composable
private fun LeavingConversation(
    chat: AssistantChat,
    isBusy: Boolean,
    waitingQuestions: List<UserQuestions.Question>,
    onAnswer: (id: Long, answer: String) -> Unit,
    onStartNew: () -> Boolean,
) = NewConversationOffer(
    isShown = isNewConversationOffered(chat.isEmpty.collectAsState().value, isBusy, isWaitingForAnswer = waitingQuestions.isNotEmpty()),
    onStartNew = {
        if (onStartNew() && waitingQuestions.isNotEmpty()) {
            chat.stop()
            // An agent that doesn't cancel its call on stopping would otherwise keep its question waiting for good.
            waitingQuestions.forEach { onAnswer(it.id, UserQuestions.LEFT_UNANSWERED) }
        }
    },
)

/**
 * The conversation's plan, if the agent laid one out, with what [approval] offers.
 */
@Composable
private fun ChatPlan(
    plan: List<PlanEntry>,
    approval: PlanApproval,
) {
    if (plan.isEmpty()) return
    HorizontalDivider()
    PlanChecklist(entries = plan, smallerModel = approval.smallerModel, onApprove = approval.onApprove)
}

/**
 * What a conversation with nothing in it says: who answers, what to ask for, and [StarterPrompts] for its [draft].
 */
@Composable
private fun Hint(
    draft: TextFieldState,
    composerFocus: FocusRequester,
) = Column(
    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
) {
    Text(
        text = LocalAgent.current.name,
        style = MaterialTheme.typography.titleSmall,
    )
    Text(
        text = stringResource(Res.string.assistant_empty),
        style = MaterialTheme.typography.bodyMedium,
    )
    StarterPrompts(draft = draft, onWritten = composerFocus::requestFocus)
    Text(
        text = if (LocalAgent.current.isTested) stringResource(Res.string.assistant_note) else stringResource(Res.string.assistant_note_untested, LocalAgent.current.name),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * The first line of what the user first asked, cut short at a word, as the conversation's name in the menu.
 */
internal fun conversationTitle(firstMessage: String): String {
    val line = firstMessage.lineSequence().first().trim()
    if (line.length <= TITLE_LENGTH) return line
    val cut = line.take(TITLE_LENGTH).substringBeforeLast(' ').ifEmpty { line.take(TITLE_LENGTH) }
    return cut.trimEnd('.', ',', ';', ':') + ELLIPSIS
}

private const val TITLE_LENGTH = 80
private const val ELLIPSIS = "…"

/**
 * How often a streaming reply is drawn again at most, rather than for each chunk.
 */
private val TRANSCRIPT_PERIOD = 50.milliseconds

@Composable
private fun rememberSystemTerminalOffer(model: AssistantPanelModel): SystemTerminalOffer? {
    if (!model.canSignInInSystemTerminal) return null
    val isOpening by model.isOpeningSystemTerminal.collectAsState()
    val hasFailed by model.systemTerminalFailed.collectAsState()
    val onContinue = remember(model) { model::signInInSystemTerminal }
    return SystemTerminalOffer(isOpening, hasFailed, onContinue)
}
