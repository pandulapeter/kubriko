/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.project.FileCheckpoint
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

/**
 * Kubriko Creator's own gate before the project's code runs, for every agent, since an agent in an auto-approve mode asks
 * nothing: the project's text reaches the model as instructions, so a cloned project could steer an agent into writing
 * code and running it. Code an agent changed since the user last played, reloaded the Scene, or allowed a run is run only
 * once the user allows it: `start_game` asks ([approve]), and the Scene editor and the game playing, on the desktop and in
 * the browser, wait with their updates ([needsApproval]).
 * What the user changed through Creator (and the code Creator regenerated after it) is never asked about, nor are
 * screenplay pages, which aren't code.
 *
 * @param changes The change lock, held while a checkpoint is taken, so it never catches a change half made.
 */
public class RunApprovals internal constructor(
    private val context: CommandContext,
    private val changes: Mutex,
) {

    /**
     * A run waiting for the user's answer.
     *
     * @param origin The assistant's conversation and tool call that asked to run.
     * @param changedCount How many files an agent changed since the last approval, or null if that couldn't be told.
     * @param changedMeanwhile The files an agent changed while the user was already asked about this run, by their paths,
     *   when it is asked again because of them.
     */
    public data class RunRequest(
        val id: Long,
        val origin: AiStepOrigin,
        val changedCount: Int?,
        val changedMeanwhile: List<String> = emptyList(),
    )

    private class Pending(
        val request: RunRequest,
        val answer: CompletableDeferred<Boolean>,
    )

    /**
     * What the files were at the last approval, or at the start of the session's first turn: null before any turn, since
     * no agent changed anything yet; [isBaselineKnown] false once one did but the files couldn't be kept. Only compared
     * ([FileCheckpoint.forComparing]), as is every checkpoint held here.
     */
    private var baseline: FileCheckpoint? = null
    private var isBaselineKnown = true
    private var hasAgentChanges = false
    private val runningTurns = HashSet<Pair<String, Int>>()
    private val lock = Any()
    private val ids = AtomicLong()
    private val waiting = ArrayList<Pending>()
    private val _requests = MutableStateFlow(emptyList<RunRequest>())

    /**
     * The runs waiting for the user's answer, the oldest first.
     */
    public val requests: StateFlow<List<RunRequest>> = _requests.asStateFlow()
    private val _needsApproval = MutableStateFlow(false)

    /**
     * Whether code an agent changed may wait to be run: while a turn of the assistant runs, and once one ended having
     * changed more than the user's own files, until the user allows a run. Cheap to read.
     */
    public val needsApproval: StateFlow<Boolean> = _needsApproval.asStateFlow()

    /**
     * Returns whether the project's code may run for [origin]: at once for an outside client (null), whose own permission
     * prompts cover its tools, and when no agent changed anything since the last approval; otherwise once the user
     * answers. What an agent changes while the question is open isn't covered by its answer, so it is asked about in turn.
     * A cancelled caller takes its request away. When the files can't be compared, it asks.
     */
    public suspend fun approve(origin: AiStepOrigin?): Boolean {
        if (origin == null) return true
        val from = synchronized(lock) { if (isBaselineKnown) baseline ?: return true else null }
        var changedMeanwhile = emptyList<String>()
        while (true) {
            val now = checkpoint()
            val changed = changesBetween(from, now)
            if (changed?.isEmpty() == true) {
                approved(now)
                return true
            }
            if (!ask(RunRequest(ids.incrementAndGet(), origin, changed?.size, changedMeanwhile))) return false
            val meanwhile = if (now == null) emptyList() else changesBetween(now, checkpoint())
            if (meanwhile?.isEmpty() == true) {
                approved(now)
                return true
            }
            changedMeanwhile = meanwhile.orEmpty()
        }
    }

    private suspend fun changesBetween(from: FileCheckpoint?, now: FileCheckpoint?): List<String>? =
        if (from == null || now == null) null else withContext(context.ioDispatcher) { agentChangesBetween(from, now) }

    /**
     * Shows [request], and returns the user's answer.
     */
    private suspend fun ask(request: RunRequest): Boolean {
        val pending = Pending(request, CompletableDeferred())
        synchronized(lock) {
            waiting += pending
            publishRequests()
        }
        return try {
            pending.answer.await()
        } finally {
            synchronized(lock) {
                waiting.remove(pending)
                publishRequests()
            }
        }
    }

    /**
     * Answers the run request [id]; nothing happens if it no longer waits.
     */
    public fun answer(id: Long, isAllowed: Boolean) {
        synchronized(lock) { waiting.firstOrNull { it.request.id == id } }?.answer?.complete(isAllowed)
    }

    /**
     * Approves the project as it is now, which the user is about to run: their own Play, or the Scene's Reload. Does
     * nothing before any turn, so playing a project no agent worked on keeps no checkpoint.
     */
    public suspend fun approveCurrent() {
        if (synchronized(lock) { baseline == null && isBaselineKnown }) return
        approved(checkpoint())
    }

    /**
     * Notes that a turn of the conversation [conversationId] began at [revision], with the files as they were then
     * ([before]; null if they couldn't be kept).
     *
     * @return The files that waited for the user's approval already, which undoing the turn leaves waiting, or null if that
     *   can't be told.
     */
    internal suspend fun onTurnBegun(conversationId: String, revision: Int, before: FileCheckpoint?): Set<String>? {
        val from = synchronized(lock) {
            if (baseline == null && isBaselineKnown) {
                baseline = before?.forComparing()
                isBaselineKnown = before != null
            }
            baseline
        }
        val unapproved = if (from == null || before == null) null else withContext(context.ioDispatcher) { agentChangesBetween(from, before).toSet() }
        synchronized(lock) {
            runningTurns += conversationId to revision
            publishNeedsApproval()
        }
        return unapproved
    }

    /**
     * Notes that a turn that began at [revision] ended, with the files as they are at [after] (null if they couldn't be
     * kept), so a turn that changed nothing but the user's files leaves nothing to approve.
     */
    internal suspend fun onTurnEnded(conversationId: String, revision: Int, after: FileCheckpoint?) {
        try {
            recheck(after)
        } finally {
            onTurnLeft(conversationId, revision)
        }
    }

    /**
     * Notes that the turn that began at [revision] runs no more, leaving what it changed to approve as it was.
     */
    internal fun onTurnLeft(conversationId: String, revision: Int): Unit = synchronized(lock) {
        runningTurns -= conversationId to revision
        publishNeedsApproval()
    }

    /**
     * Notes that the conversation [conversationId] ended, so none of its turns runs any more.
     */
    internal fun onConversationForgotten(conversationId: String): Unit = synchronized(lock) {
        runningTurns.removeAll { it.first == conversationId }
        publishNeedsApproval()
    }

    /**
     * Compares the files at [now] (taken now if null and possible) with the last approval, after they were put back or a
     * turn ended, so that nothing is left to approve once only the user's changes are left.
     */
    internal suspend fun recheck(now: FileCheckpoint? = null) {
        val from = synchronized(lock) { if (isBaselineKnown) baseline ?: return else null }
        val checkpoint = now ?: checkpoint()
        val hasChanges = from == null || checkpoint == null || withContext(context.ioDispatcher) { agentChangesBetween(from, checkpoint) }.isNotEmpty()
        synchronized(lock) {
            hasAgentChanges = hasChanges
            publishNeedsApproval()
        }
    }

    private fun approved(now: FileCheckpoint?) = synchronized(lock) {
        baseline = now
        isBaselineKnown = now != null
        hasAgentChanges = false
        publishNeedsApproval()
    }

    /**
     * The files that changed between [from] and [now] that weren't Creator's alone, written for the user: changed by an
     * agent's own tools, by a command of an agent, or since by someone else, or holding what one of them wrote before
     * Creator changed it for the user. A file created and gone since counts too while the user's changes are left, since
     * a rename carries what it held into one of theirs. Screenplay pages aren't code. Reads the disk.
     */
    private fun agentChangesBetween(from: FileCheckpoint, now: FileCheckpoint): List<String> {
        val root = context.project.rootDirectory.absoluteFile
        val ownWrites = context.scenes.ownWrites
        val writers = ownWrites.writersSince(from.ownWritesGeneration).mapKeys { (file, _) -> file.relativeTo(root).invariantSeparatorsPath }
        val found = ownWrites.foundSince(from, root)
        fun isAgents(path: String) = path in found || writers[path].orEmpty().any { it != OwnWrites.USER && it != OwnWrites.CREATOR }
        fun isTakenOver(path: String) = path !in from && path !in now && OwnWrites.USER in writers[path].orEmpty() && isAgents(path)
        val (agents, users) = from.changesUntil(now).filter { PageNaming.nameOf(it) == null }
            .partition { path -> path !in writers || isAgents(path) || !ownWrites.isAsLastWritten(File(root, path)) }
        val takenOver = if (users.any { OwnWrites.USER in writers.getValue(it) }) writers.keys.filter { PageNaming.nameOf(it) == null && isTakenOver(it) } else emptyList()
        return agents + takenOver
    }

    private suspend fun checkpoint(): FileCheckpoint? = changes.withLock {
        context.blockTypes?.awaitWrites()
        try {
            withContext(context.ioDispatcher) { context.checkpoints.take().also(context.checkpoints::release) }.forComparing()
        } catch (_: IOException) {
            null
        }
    }

    private fun publishRequests() {
        _requests.value = waiting.map { it.request }
    }

    private fun publishNeedsApproval() {
        _needsApproval.value = runningTurns.isNotEmpty() || hasAgentChanges
    }
}
