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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.agentclientprotocol.model.StopReason
import com.agentclientprotocol.model.ToolCallId
import com.agentclientprotocol.model.ToolCallStatus
import com.pandulapeter.kubrikoCreator.ai.assistant.ConversationMatch
import com.pandulapeter.kubrikoCreator.ai.assistant.FailureReason
import com.pandulapeter.kubrikoCreator.ai.assistant.TranscriptItem
import com.pandulapeter.kubrikoCreator.commands.AiStep
import com.pandulapeter.kubrikoCreator.commands.UserQuestions
import com.pandulapeter.kubrikoCreator.ui.canBeShown
import com.pandulapeter.kubrikoCreator.ui.commandTitle
import com.pandulapeter.kubrikoCreator.ui.components.FailureDetails
import com.pandulapeter.kubrikoCreator.ui.components.MarkdownText
import com.pandulapeter.kubrikoCreator.ui.components.Spinner
import com.pandulapeter.kubrikoCreator.ui.description
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.assistant_failure_agent_not_answering
import kubriko.creator.generated.resources.assistant_failure_agent_not_started
import kubriko.creator.generated.resources.assistant_failure_agent_stopped
import kubriko.creator.generated.resources.assistant_failure_auth_required
import kubriko.creator.generated.resources.assistant_failure_conversation_lost
import kubriko.creator.generated.resources.assistant_failure_download_cancelled
import kubriko.creator.generated.resources.assistant_failure_model_not_switched
import kubriko.creator.generated.resources.assistant_failure_node_missing
import kubriko.creator.generated.resources.assistant_failure_prompt_failed
import kubriko.creator.generated.resources.assistant_failure_shell_not_answering
import kubriko.creator.generated.resources.assistant_failure_uv_missing
import kubriko.creator.generated.resources.assistant_thinking
import kubriko.creator.generated.resources.assistant_tool_failed
import kubriko.creator.generated.resources.assistant_turn_cancelled
import kubriko.creator.generated.resources.assistant_turn_max_tokens
import kubriko.creator.generated.resources.assistant_turn_max_turn_requests
import kubriko.creator.generated.resources.assistant_turn_refused
import kubriko.creator.generated.resources.assistant_working
import kubriko.creator.generated.resources.ic_ai
import kubriko.creator.generated.resources.ic_check
import kubriko.creator.generated.resources.ic_chevron
import kubriko.creator.generated.resources.ic_code
import kubriko.creator.generated.resources.ic_warning
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A conversation's messages, thoughts, and tool calls, following the newest as it streams in.
 *
 * @param isBusy Whether the agent works on a turn, shown at the end until it writes something.
 * @param steps The AI step each of Kubriko Creator's tool calls made, by the call's ID ([aiStepsOf]).
 * @param onShowStep Goes to what a step worked on, in the editor.
 * @param isTurnReviewShown Whether turns that changed the project end with Keep and Undo.
 * @param onKeepChanges Keeps what the turn that began at a revision changed.
 * @param onUndoChanges Reverts what the turn that began at a revision changed.
 * @param questions The agent's questions waiting for an answer, each under the tool call that asked it ([questionsOf]).
 * @param canSendMessage Whether the conversation takes a message now, which a late answer ([isLate]) is sent as.
 * @param composerQuestionId The question the composer answers ([waitingQuestions]' newest), whose card needs no field of its own.
 * @param onAnswer Answers a question, telling whether the agent stopped waiting for it.
 * @param runRequests The conversation's requests to start the game with code an agent changed, and what answers them.
 * @param jumpTo A message a search of the conversations found, given once the conversation holds its whole history, which
 *   the list scrolls to ([jumpIndexOf]), no longer following the end, and hands back through [onJumped], found or not.
 */
@Composable
internal fun AssistantTranscriptList(
    items: List<TranscriptItem>,
    isBusy: Boolean,
    steps: Map<ToolCallId, AiStep>,
    onShowStep: (AiStep) -> Unit,
    modifier: Modifier = Modifier,
    isTurnReviewShown: Boolean = false,
    onKeepChanges: (sinceRevision: Int) -> Unit = {},
    onUndoChanges: (sinceRevision: Int) -> Unit = {},
    questions: TranscriptQuestions = TranscriptQuestions.None,
    canSendMessage: Boolean = false,
    composerQuestionId: Long? = null,
    onAnswer: (question: UserQuestions.Question, answer: String, isLate: Boolean) -> Unit = { _, _, _ -> },
    runRequests: RunRequests = RunRequests.None,
    jumpTo: ConversationMatch? = null,
    onJumped: () -> Unit = {},
) {
    val shownItems = remember(items, isTurnReviewShown) { shownItemsOf(items, isTurnReviewShown) }
    val keys = rememberReusing(shownItems, emptyList(), ::transcriptKeysOf)
    val toolCalls = rememberReusing(shownItems, emptyList(), ::toolCallsOf)
    val turnReviewStates = rememberReusing(items, emptyMap(), ::turnReviewStatesOf)
    val isWaitingForAnswer = remember(questions, toolCalls, isBusy, runRequests) { runRequests.requests.isNotEmpty() || questions.waitingQuestions(toolCalls, isBusy).isNotEmpty() }
    val listState = rememberLazyListState()
    val last = shownItems.lastOrNull()
    var isFollowing by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        var previous = TranscriptScroll(0, 0)
        snapshotFlow { TranscriptScroll(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) to listState.canScrollForward }
            .collect { (current, canScrollForward) ->
                isFollowing = followsEnd(isFollowing, previous, current, canScrollForward)
                previous = current
            }
    }
    val currentItems by rememberUpdatedState(shownItems)
    LaunchedEffect(jumpTo) {
        val match = jumpTo ?: return@LaunchedEffect
        // The transcript shown is throttled, so the history a ready conversation holds may still be on its way.
        val index = withTimeoutOrNull(JUMP_WAIT_IN_MILLISECONDS) { snapshotFlow { jumpIndexOf(currentItems, match) }.filterNotNull().first() }
        if (index != null) {
            isFollowing = false
            listState.scrollToItem(index)
        }
        onJumped()
    }
    LaunchedEffect(shownItems.size, (last as? TranscriptItem.AgentMessage)?.text?.length, isBusy, questions, runRequests) {
        if (isFollowing && shownItems.isNotEmpty()) listState.scrollToItem(shownItems.lastIndex + if (isBusy) 1 else 0, Int.MAX_VALUE)
    }
    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(shownItems, key = { index, _ -> keys[index] }, contentType = { _, item -> item::class }) { _, item ->
            when (item) {
                is TranscriptItem.UserMessage -> UserMessage(item.text)
                is TranscriptItem.AgentMessage -> SelectionContainer { MarkdownText(item.text, links = LocalTranscriptLinks.current) }
                is TranscriptItem.Thought -> Thought(item.text)
                is TranscriptItem.ToolCall -> Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ToolCallCard(
                        toolCall = item,
                        step = steps[item.id],
                        onShowStep = onShowStep,
                    )
                    questions.byToolCall[item.id]?.let { question ->
                        TranscriptQuestion(question, isLate(item, isBusy), canSendMessage, question.id == composerQuestionId, onAnswer)
                    }
                }
                is TranscriptItem.TurnChanges -> TurnChangesCard(
                    changes = item,
                    review = turnReviewStates[item.sinceRevision],
                    isBusy = isBusy,
                    showsUndo = !isTurnReviewShown,
                    onUndo = { onUndoChanges(item.sinceRevision) },
                )
                is TranscriptItem.TurnReview -> TurnReviewCard(
                    review = item,
                    isBusy = isBusy,
                    onKeep = { onKeepChanges(item.sinceRevision) },
                    onUndo = { onUndoChanges(item.sinceRevision) },
                )
                is TranscriptItem.TurnEnded -> Notice(stringResource(item.reason.description()))
                is TranscriptItem.Failure -> FailureNotice(
                    reason = item.reason,
                    details = item.details,
                )
            }
        }
        items(questions.trailing, key = { "question-${it.id}" }) { question ->
            TranscriptQuestion(question, isLate(toolCall = null, isBusy = isBusy), canSendMessage, question.id == composerQuestionId, onAnswer)
        }
        items(runRequests.requests, key = { "run-${it.id}" }) { request ->
            RunApprovalCard(request = request, onAnswer = { isAllowed -> runRequests.onAnswer(request.id, isAllowed) })
        }
        if (isBusy && last !is TranscriptItem.AgentMessage && !isWaitingForAnswer) {
            item { Working() }
        }
    }
}

@Composable
private fun TranscriptQuestion(
    question: UserQuestions.Question,
    isLate: Boolean,
    canSendMessage: Boolean,
    isAnsweredByComposer: Boolean,
    onAnswer: (question: UserQuestions.Question, answer: String, isLate: Boolean) -> Unit,
) = QuestionCard(
    question = question,
    onAnswer = { onAnswer(question, it, isLate) },
    isLate = isLate,
    isEnabled = !isLate || canSendMessage,
    hasOwnAnswerField = isLate || !isAnsweredByComposer,
)

@Composable
private fun UserMessage(
    text: String,
) = Box(
    modifier = Modifier.fillMaxWidth(),
    contentAlignment = Alignment.CenterEnd,
) {
    SelectionContainer {
        Text(
            modifier = Modifier
                .padding(start = 32.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun Thought(
    text: String,
) = Column {
    var isExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().clickable { isExpanded = !isExpanded }.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(16.dp).rotate(if (isExpanded) 0f else -90f),
            painter = painterResource(Res.drawable.ic_chevron),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            modifier = Modifier.padding(start = 4.dp),
            text = stringResource(Res.string.assistant_thinking),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (isExpanded) {
        Text(
            modifier = Modifier.padding(start = 20.dp, top = 4.dp),
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ToolCallCard(
    toolCall: TranscriptItem.ToolCall,
    step: AiStep?,
    onShowStep: (AiStep) -> Unit,
) = Row(
    modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(MaterialTheme.colorScheme.surfaceContainer)
        .then(if (step != null && step.canBeShown()) Modifier.clickable { onShowStep(step) } else Modifier)
        .padding(horizontal = 10.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(
        modifier = Modifier.size(16.dp),
        painter = painterResource(if (toolCall.creatorToolName != null) Res.drawable.ic_ai else Res.drawable.ic_code),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
    )
    Column(
        modifier = Modifier.weight(1f),
    ) {
        val title = creatorToolTitleOf(toolCall)?.let { stringResource(it) } ?: toolCall.title
        Text(
            text = if (toolCall.status == ToolCallStatus.FAILED) stringResource(Res.string.assistant_tool_failed, title) else title,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        step?.target?.let { target ->
            Text(
                text = target.description(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    when (toolCall.status) {
        ToolCallStatus.COMPLETED -> StatusIcon(Res.drawable.ic_check)
        ToolCallStatus.FAILED -> StatusIcon(Res.drawable.ic_warning, isError = true)
        else -> Spinner(
            modifier = Modifier.size(14.dp),
        )
    }
}

@Composable
private fun StatusIcon(
    icon: DrawableResource,
    isError: Boolean = false,
) = Icon(
    modifier = Modifier.size(16.dp),
    painter = painterResource(icon),
    contentDescription = null,
    tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun Working() = Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Spinner(
        modifier = Modifier.size(14.dp),
    )
    Text(
        text = stringResource(Res.string.assistant_working),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Notice(
    text: String,
    isError: Boolean = false,
) = Text(
    text = text,
    style = MaterialTheme.typography.bodySmall,
    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
)

/**
 * The title of the Kubriko Creator command [toolCall] runs, or null if it runs a tool of the agent's own.
 */
internal fun creatorToolTitleOf(toolCall: TranscriptItem.ToolCall) = toolCall.creatorToolName?.let(::commandTitle)

private fun StopReason.description() = when (this) {
    StopReason.REFUSAL -> Res.string.assistant_turn_refused
    StopReason.MAX_TOKENS -> Res.string.assistant_turn_max_tokens
    StopReason.MAX_TURN_REQUESTS -> Res.string.assistant_turn_max_turn_requests
    else -> Res.string.assistant_turn_cancelled
}

@Composable
private fun FailureNotice(
    reason: FailureReason,
    details: String?,
) = Column(
    verticalArrangement = Arrangement.spacedBy(2.dp),
) {
    Notice(
        text = reason.description(),
        isError = true,
    )
    details?.takeIf { it.isNotBlank() }?.let { FailureDetails(it) }
}

/**
 * What the panel says about [this] failure, in one plain sentence; the error's own words go under it ([FailureDetails]).
 */
@Composable
internal fun FailureReason.description(): String = stringResource(
    when (this) {
        FailureReason.NODE_MISSING -> Res.string.assistant_failure_node_missing
        FailureReason.UV_MISSING -> Res.string.assistant_failure_uv_missing
        FailureReason.SHELL_NOT_ANSWERING -> Res.string.assistant_failure_shell_not_answering
        FailureReason.DOWNLOAD_CANCELLED -> Res.string.assistant_failure_download_cancelled
        FailureReason.AGENT_NOT_STARTED -> Res.string.assistant_failure_agent_not_started
        FailureReason.AGENT_NOT_ANSWERING -> Res.string.assistant_failure_agent_not_answering
        FailureReason.AGENT_STOPPED -> Res.string.assistant_failure_agent_stopped
        FailureReason.CONVERSATION_LOST -> Res.string.assistant_failure_conversation_lost
        FailureReason.AUTH_REQUIRED -> Res.string.assistant_failure_auth_required
        FailureReason.PROMPT_FAILED -> Res.string.assistant_failure_prompt_failed
        FailureReason.MODEL_NOT_SWITCHED -> Res.string.assistant_failure_model_not_switched
    },
    LocalAgent.current.name,
)

/**
 * How long the list waits for the message a search found to arrive before it gives up on scrolling to it.
 */
private const val JUMP_WAIT_IN_MILLISECONDS = 2_000L
