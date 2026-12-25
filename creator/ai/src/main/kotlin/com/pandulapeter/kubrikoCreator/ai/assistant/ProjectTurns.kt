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
import com.agentclientprotocol.model.ToolKind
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
 * @param readsClaudeFiles Whether the agent reads the `CLAUDE.md` of the folders it works in by itself.
 * @param isStopRequested Whether the user asked to stop the turn that runs.
 */
internal class ProjectTurns(
    private val project: OpenProjectAccess,
    private val transcript: MutableStateFlow<AssistantTranscript>,
    private val toolsId: StateFlow<String?>,
    private val readsClaudeFiles: Boolean,
    private val isStopRequested: () -> Boolean,
) {
    /**
     * The files the agent read or edited so far, or was told to read, as it wrote their paths.
     */
    private val knownPaths = LinkedHashSet<String>()

    /**
     * Sends [content] as a turn that begins at [revision], so that it can be undone however it ends. Mistakes it left in the
     * project's files are handed back to the agent once, as part of the turn, and so are the rules of the folders it changed
     * files in without having read them. A Stop while no prompt runs (the files are kept or checked) keeps the next one from
     * being sent.
     *
     * @param onSending Called right before [content] is sent.
     */
    suspend fun run(conversation: AgentConversation, content: List<ContentBlock>, revision: Int?, onSending: () -> Unit): PromptResponse {
        val toolsId = toolsId.value
        if (revision == null || toolsId == null) return content.sendTo(conversation, revision, onSending)
        project.beginTurn(toolsId, revision)
        val edited = LinkedHashSet<String>()
        try {
            if (isStopRequested()) return PromptResponse(StopReason.CANCELLED)
            val response = content.sendTo(conversation, revision, onSending, edited)
            if (response.stopReason != StopReason.END_TURN) return response
            val rules = if (edited.isEmpty()) emptyList() else project.rulesUnreadFor(edited, knownPaths, readsClaudeFiles)
            val mistakes = project.newMistakes(toolsId, revision, goesOn = rules.isNotEmpty())
            val lines = listOfNotNull(
                (MISTAKES_LEAD + mistakes.joinToString("\n")).takeIf { mistakes.isNotEmpty() },
                (RULES_LEAD + rules.joinToString("\n")).takeIf { rules.isNotEmpty() },
            )
            if (lines.isEmpty() || isStopRequested()) return response
            knownPaths += rules
            return listOf(ContentBlock.Text(lines.joinToString("\n\n"))).sendTo(conversation, revision)
        } finally {
            val forgotten = withContext(NonCancellable) { project.endTurn(toolsId, revision) }
            forgotten.forEach { old -> transcript.update { it.withTurnReviewState(old, TranscriptItem.TurnReview.State.NOT_UNDONE) } }
        }
    }

    private suspend fun List<ContentBlock>.sendTo(conversation: AgentConversation, revision: Int?, onSending: () -> Unit = {}, editedInTurn: MutableSet<String> = HashSet()) = conversation.prompt(this, onSending) { update, toolCall ->
        transcript.update { it.withUpdate(update) }
        val edited = toolCall?.editedPaths.orEmpty()
        // One refused or failed has changed and told nothing.
        if (toolCall?.status == ToolCallStatus.COMPLETED) {
            editedInTurn += edited
            if (edited.isNotEmpty() || toolCall.kind == ToolKind.READ) knownPaths += toolCall.paths
        }
        val toolsId = toolsId.value
        if (edited.isNotEmpty() && revision != null && toolsId != null) project.noteEdits(toolsId, revision, edited)
    }

    /**
     * Shows what the agent reports while no turn of the conversation runs, and has what a task it left in the background
     * changes wait for the user before it is run, until its tool call ends, also during a later turn or with the agent's
     * process ([AgentConversation.updates]), or a whole turn passes without a word of it. A call that says it only reads
     * counts too, since nothing would compare the files otherwise if it is wrong. Never returns.
     */
    suspend fun followBetweenTurns(conversation: AgentConversation) {
        val calls = RunningToolCalls()
        conversation.updates.collect { update ->
            transcript.update { it.withUpdate(update) }
            val call = calls.follow(update) ?: return@collect
            if (!call.hasEnded && call.toolCallId !in calls.ids) return@collect
            val toolsId = toolsId.value ?: return@collect
            project.noteLateWork(toolsId, call.toolCallId.value, call.editedPaths, isOver = call.hasEnded)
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

/**
 * What the agent is told before the rules it changed files under without reading them.
 */
private const val RULES_LEAD = "You changed files in folders whose rules you haven't read. Read these, and correct what you changed where it goes against them, saying nothing if it doesn't:\n"
