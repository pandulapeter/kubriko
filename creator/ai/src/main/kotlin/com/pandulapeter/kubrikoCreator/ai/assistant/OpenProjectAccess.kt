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

import com.pandulapeter.kubrikoCreator.commands.ChangeLog
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.ConversationPlans
import com.pandulapeter.kubrikoCreator.commands.ConversationSummaries
import com.pandulapeter.kubrikoCreator.commands.PlanStep
import com.pandulapeter.kubrikoCreator.commands.UndoneTurn
import com.pandulapeter.kubrikoCreator.context.ConversationStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * What a conversation needs from the project open at the time. A conversation lives within one open project, since the
 * assistant ends its conversations whenever the project changes and starts them only once one is open, so what a
 * conversation reads of it once (the plan it follows) stays the project's for as long as the conversation lasts.
 */
public interface OpenProjectAccess {

    /**
     * The digest of the open project, which a conversation starts or is continued with, or null when none is open.
     *
     * @param readsClaudeFiles Whether the agent reads the `CLAUDE.md` of the folders it works in by itself
     *   ([AgentProfile.readsClaudeFiles]), rather than being told where they are.
     */
    public suspend fun digest(readsClaudeFiles: Boolean): String?

    /** The open project's changes, which a prompt sums up for the agent when the user made some since its last turn. */
    public fun changeLog(): ChangeLog?

    /** Notes that a conversation's turn begins, at the project's [revision], so that it can be undone. */
    public suspend fun beginTurn(toolsId: String, revision: Int)

    /** Notes that the agent edits the files at [paths] itself in the turn that began at [revision]. */
    public fun noteEdits(toolsId: String, revision: Int, paths: List<String>)

    /**
     * Notes that the agent's tool call [callId] works on the project with no turn running, in a task the agent left in the
     * background, editing the files at [paths] itself: what it changes waits for the user before it is run, though no
     * turn's Undo has it.
     *
     * @param isOver Whether the call ended, so that nothing waits for it if it changed nothing.
     */
    public fun noteLateWork(toolsId: String, callId: String, paths: List<String>, isOver: Boolean)

    /**
     * The files with the rules of the folders whose files at [edited] an agent changed, but for those at [known], which it
     * already knows of or reads by itself ([AgentProfile.readsClaudeFiles]).
     */
    public suspend fun rulesUnreadFor(edited: Collection<String>, known: Collection<String>, readsClaudeFiles: Boolean): List<String>

    /**
     * The mistakes in the project's files that weren't there when the turn that began at [revision] did, each on a line.
     *
     * @param goesOn Whether the agent is prompted again in the turn even without any.
     */
    public suspend fun newMistakes(toolsId: String, revision: Int, goesOn: Boolean): List<String>

    /**
     * Notes that the turn that began at [revision] ended, adding what it changed in files to the [changeLog], and returns the
     * revisions at which the conversation's oldest turns began, which can no longer be undone since.
     */
    public suspend fun endTurn(toolsId: String, revision: Int): List<Int>

    /**
     * Undoes the turn that began at a revision ([AssistantChat]'s Undo), telling what was left of it, or null if there is no
     * such turn to undo.
     */
    public suspend fun undoTurn(toolsId: String, sinceRevision: Int): UndoneTurn?

    /** Forgets the turn that began at a revision, whose changes the user kept ([AssistantChat]'s Keep). */
    public fun keepTurn(toolsId: String, sinceRevision: Int)

    /** What the conversation at a tool address noted for the next one since it last took it ([ConversationSummaries]). */
    public fun takeSummary(toolsId: String): String?

    /** The plan the conversation at a tool address lays out with Kubriko Creator's tool, each time it sets one ([ConversationPlans]). */
    public fun planOf(toolsId: String): Flow<List<PlanStep>>

    /** Forgets the plan, the questions, and the turns of the conversation at a tool address, once it ended. */
    public fun forgetConversation(toolsId: String)

    public companion object {
        /** No project, ever. */
        public val None: OpenProjectAccess = object : OpenProjectAccess {
            override suspend fun digest(readsClaudeFiles: Boolean): String? = null

            override fun changeLog(): ChangeLog? = null

            override suspend fun beginTurn(toolsId: String, revision: Int) = Unit

            override fun noteEdits(toolsId: String, revision: Int, paths: List<String>) = Unit

            override fun noteLateWork(toolsId: String, callId: String, paths: List<String>, isOver: Boolean) = Unit

            override suspend fun rulesUnreadFor(edited: Collection<String>, known: Collection<String>, readsClaudeFiles: Boolean): List<String> = emptyList()

            override suspend fun newMistakes(toolsId: String, revision: Int, goesOn: Boolean): List<String> = emptyList()

            override suspend fun endTurn(toolsId: String, revision: Int): List<Int> = emptyList()

            override suspend fun undoTurn(toolsId: String, sinceRevision: Int): UndoneTurn? = null

            override fun keepTurn(toolsId: String, sinceRevision: Int) = Unit

            override fun takeSummary(toolsId: String): String? = null

            override fun planOf(toolsId: String): Flow<List<PlanStep>> = emptyFlow()

            override fun forgetConversation(toolsId: String) = Unit
        }

        /** The project whose commands [executor] gives, if one is open. */
        public fun of(executor: () -> CommandExecutor?): OpenProjectAccess = object : OpenProjectAccess {
            override suspend fun digest(readsClaudeFiles: Boolean): String? = executor()?.context?.let { ConversationStart.of(it, readsClaudeFiles) }

            override fun changeLog(): ChangeLog? = executor()?.changeLog

            override suspend fun beginTurn(toolsId: String, revision: Int) {
                executor()?.turns?.begin(toolsId, revision)
            }

            override fun noteEdits(toolsId: String, revision: Int, paths: List<String>) {
                executor()?.turns?.noteEdits(toolsId, revision, paths)
            }

            override fun noteLateWork(toolsId: String, callId: String, paths: List<String>, isOver: Boolean) {
                executor()?.turns?.noteLateWork(toolsId, callId, paths, isOver)
            }

            override suspend fun rulesUnreadFor(edited: Collection<String>, known: Collection<String>, readsClaudeFiles: Boolean): List<String> = executor()?.turns?.rulesUnreadFor(edited, known, readsClaudeFiles).orEmpty()

            override suspend fun newMistakes(toolsId: String, revision: Int, goesOn: Boolean): List<String> = executor()?.turns?.newMistakes(toolsId, revision, goesOn).orEmpty()

            override suspend fun endTurn(toolsId: String, revision: Int): List<Int> = executor()?.turns?.end(toolsId, revision).orEmpty()

            override suspend fun undoTurn(toolsId: String, sinceRevision: Int): UndoneTurn? = executor()?.turns?.undo(toolsId, sinceRevision)

            override fun keepTurn(toolsId: String, sinceRevision: Int) {
                executor()?.turns?.keep(toolsId, sinceRevision)
            }

            override fun takeSummary(toolsId: String): String? = executor()?.context?.summaries?.take(toolsId)

            override fun planOf(toolsId: String): Flow<List<PlanStep>> = executor()?.context?.plans?.of(toolsId) ?: emptyFlow()

            override fun forgetConversation(toolsId: String) {
                executor()?.let { executor ->
                    executor.context.plans.forget(toolsId)
                    executor.context.questions.endAll(toolsId)
                    executor.turns.forget(toolsId)
                }
            }
        }
    }
}
