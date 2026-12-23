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
import com.agentclientprotocol.model.PromptResponse
import com.agentclientprotocol.model.StopReason
import com.agentclientprotocol.model.ToolCallStatus
import com.pandulapeter.kubrikoCreator.commands.ChangeLog
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * Runs a conversation's turns so that what each changes in the project shows in its [transcript] and can be undone.
 *
 * @param toolsId The ID of the address at which the conversation reaches Kubriko Creator's tools.
 * @param isStopRequested Whether the user asked to stop the turn that runs.
 */
internal class ProjectTurns(
    private val project: OpenProjectAccess,
    private val transcript: MutableStateFlow<AssistantTranscript>,
    private val toolsId: StateFlow<String?>,
    private val isStopRequested: () -> Boolean,
) {

    /**
     * Sends [content] as a turn that begins at [revision], so that it can be undone however it ends. Mistakes it left in the
     * project's files are handed back to the agent once, as part of the turn. A Stop while no prompt runs (the files are kept
     * or checked) keeps the next one from being sent.
     *
     * @param onSending Called right before [content] is sent.
     */
    suspend fun run(conversation: AgentConversation, content: List<ContentBlock>, revision: Int?, onSending: () -> Unit): PromptResponse {
        val toolsId = toolsId.value
        if (revision == null || toolsId == null) return content.sendTo(conversation, revision, onSending)
        project.beginTurn(toolsId, revision)
        try {
            if (isStopRequested()) return PromptResponse(StopReason.CANCELLED)
            val response = content.sendTo(conversation, revision, onSending)
            val mistakes = if (response.stopReason == StopReason.END_TURN) project.newMistakes(toolsId, revision) else emptyList()
            if (mistakes.isEmpty() || isStopRequested()) return response
            return listOf(ContentBlock.Text(MISTAKES_LEAD + mistakes.joinToString("\n"))).sendTo(conversation, revision)
        } finally {
            val forgotten = withContext(NonCancellable) { project.endTurn(toolsId, revision) }
            forgotten.forEach { old -> transcript.update { it.withTurnReviewState(old, TranscriptItem.TurnReview.State.NOT_UNDONE) } }
        }
    }

    private suspend fun List<ContentBlock>.sendTo(conversation: AgentConversation, revision: Int?, onSending: () -> Unit = {}) = conversation.prompt(this, onSending) { update, toolCall ->
        transcript.update { it.withUpdate(update) }
        val edited = toolCall?.editedPaths.orEmpty()
        val toolsId = toolsId.value
        if (edited.isNotEmpty() && revision != null && toolsId != null) project.noteEdits(toolsId, revision, edited)
    }

    /**
     * Shows what the agent reports while no turn of the conversation runs, and has what a task it left in the background
     * changes wait for the user before it is run, until its tool call ends, also during a later turn or with the agent's
     * process ([AgentConversation.updates]). A call that says it only reads counts too, since nothing would compare the
     * files otherwise if it is wrong. Never returns.
     */
    suspend fun followBetweenTurns(conversation: AgentConversation) {
        val calls = RunningToolCalls()
        conversation.updates.collect { update ->
            transcript.update { it.withUpdate(update) }
            val call = calls.follow(update) ?: return@collect
            val isOver = call.status == ToolCallStatus.COMPLETED || call.status == ToolCallStatus.FAILED
            val toolsId = toolsId.value ?: return@collect
            runIgnoringFailure { project.noteLateWork(toolsId, call.toolCallId.value, call.editedPaths, isOver) }
        }
    }

    /**
     * Shows what the turn that began at [revision] changed, going by [log].
     */
    fun showChanges(log: ChangeLog?, revision: Int?) {
        if (log == null || revision == null) return
        val toolsId = toolsId.value
        transcript.update { transcript -> transcript.withTurnChanges(revision, log.since(revision).filter { it.step == null && it.origin?.conversationId == toolsId }) }
    }
}

/**
 * What the agent is told before the mistakes its turn left.
 */
private const val MISTAKES_LEAD = "Kubriko Creator found mistakes in the files you changed. Fix them, and tell the user only what matters to them:\n"
