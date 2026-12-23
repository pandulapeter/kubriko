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

import com.pandulapeter.kubrikoCreator.project.BuildFiles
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
import java.util.concurrent.atomic.AtomicLong

/**
 * Kubriko Creator's own gate before the project's code runs, for every agent, since an agent in an auto-approve mode asks
 * nothing: the project's text reaches the model as instructions, so a cloned project could steer an agent into writing
 * code and running it. Code an agent changed since the user last played, reloaded the Scene, or allowed a run is run only
 * once the user allows it: `start_game` asks ([reject]), as does `build` once a build file changed, and the Scene editor
 * and the game playing, on the desktop and in the browser, wait with their updates ([needsApproval]).
 * What the user changed through Creator (and the code Creator regenerated after it) is never asked about, nor are
 * screenplay pages, which aren't code. A file an agent said it edited where no checkpoint sees it can't be compared, so it
 * is always asked about ([UncoveredEdits]).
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
     * @param isBuildOnly Whether the project would only be built, so what changed is what building runs.
     * @param changedMeanwhile The files an agent changed while the user was already asked about this run, or while the
     *   project was built for it, by their paths, when it is asked again because of them.
     * @param uncovered The files among those changed that Undo doesn't reach and version control may not show, by their
     *   paths ([UncoveredEdits]).
     * @param unread The files and folders that couldn't be read, so that an agent may have changed them too, by their paths.
     *   Making them readable, or moving them out of the project, keeps them from being asked about.
     */
    public data class RunRequest(
        val id: Long,
        val origin: AiStepOrigin,
        val changedCount: Int?,
        val changedMeanwhile: List<String> = emptyList(),
        val isBuildOnly: Boolean = false,
        val uncovered: List<String> = emptyList(),
        val unread: List<String> = emptyList(),
    )

    private class Pending(
        val request: RunRequest,
        val answer: CompletableDeferred<Boolean>,
    )

    /**
     * The files at an approval, or at the start of the session's first turn; null if they couldn't even be listed. Only
     * compared ([FileCheckpoint.forComparing]), as is every checkpoint held here.
     *
     * @param edit The last of the [uncoveredEdits] made by then.
     * @param work What [AgentWork.count] was then.
     * @param generation What [OwnWrites.generation] was then.
     */
    private class Moment(
        val files: FileCheckpoint?,
        val edit: Long,
        val work: Long,
        val generation: Long,
    )

    /**
     * What would run, and so what is compared: everything, the build files ([BuildFiles]), or, where building runs modules of
     * the project too ([BuildFiles.runModules]), everything again, though allowing it doesn't allow running the game.
     */
    private enum class Scope { RUN, BUILD, BUILD_WITH_MODULES }

    /**
     * What each file is compared with: the build files, the others where a build runs them, and the others where the game
     * does, which allowing a build leaves to approve.
     */
    private class Baselines(
        val build: Moment,
        val builtModules: Moment,
        val code: Moment,
    ) {
        constructor(all: Moment) : this(all, all, all)

        fun with(now: Moment, scope: Scope) = Baselines(
            build = now,
            builtModules = if (scope == Scope.BUILD) builtModules else now,
            code = if (scope == Scope.RUN) now else code,
        )
    }

    /**
     * @param unread The files and folders that can't be told to be as they were, since they couldn't be read.
     */
    private class Changes(
        val covered: List<String>,
        val uncovered: List<String>,
        val unread: List<String> = emptyList(),
    ) {
        val all get() = covered + uncovered
        val isEmpty get() = all.isEmpty() && unread.isEmpty()
    }

    /**
     * Null before any turn, since no agent changed anything yet.
     */
    private var baselines: Baselines? = null
    private val uncoveredEdits = UncoveredEdits(context.project.rootDirectory, context.checkpoints)

    /**
     * What comparing the files with the last approval told last ([noteCompared]), and which checkpoint it was that was
     * compared then ([FileCheckpoint.order]).
     */
    private var hasAgentChanges = false
    private var lastCompared = 0L

    /**
     * What [AgentWork.count] was when work last ended with nobody comparing what it changed: only files taken later can
     * tell that nothing is left to approve.
     */
    private var lastUncompared = 0L
    private val work = AgentWork()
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
     * Whether code an agent changed may wait to be run: while a turn of the assistant runs, or a task one left in
     * the background, and once either ended having changed more than the user's own files, until the user allows a run.
     * Cheap to read.
     */
    public val needsApproval: StateFlow<Boolean> = _needsApproval.asStateFlow()

    /**
     * Why [command] may not run for [origin] (null for an outside client), or null if it may, which is asked before it begins
     * and, once it [hasBegun], before the project it built runs ([ActionCommand.run]).
     */
    internal suspend fun reject(command: ActionCommand<*>, origin: AiStepOrigin?, hasBegun: Boolean = false): Rejection? {
        if (!command.runsProjectCode && !command.runsBuildFiles) return null
        val isBuildOnly = !command.runsProjectCode
        return when {
            origin == null -> if (waitsForUser(isBuildOnly)) Rejection(CommandProblem.RUN_WAITS_FOR_USER) else null
            approve(origin, isBuildOnly, hasBegun) -> null
            else -> Rejection(CommandProblem.RUN_DECLINED)
        }
    }

    /**
     * Returns whether the project's code may run for [origin]: at once when no agent changed anything since the last
     * approval, otherwise once the user answers. What an agent changes while the question is open isn't covered by its
     * answer, so it is asked about in turn. A cancelled caller takes its request away. When something can't be compared, it
     * asks, and once more when the project is built, unless no agent worked in between ([hasAgentWorkedSince]).
     *
     * @param isBuildOnly Whether the project is only built, which runs its build files, and the modules they hand to a
     *   processor.
     * @param hasBegun Whether the run was allowed already and the project built since, so that what an agent changed is what
     *   it changed meanwhile.
     */
    private suspend fun approve(origin: AiStepOrigin, isBuildOnly: Boolean = false, hasBegun: Boolean = false): Boolean {
        if (!hasBaselines()) return true
        val mustBeAtWork = hasBegun || work.isGoingOnIn(origin.conversationId)
        var changedMeanwhile = emptyList<String>()
        while (true) {
            val now = moment()
            val scope = scopeOf(isBuildOnly, now)
            val changed = unapprovedAt(now, scope, isAllowedAsSuch = hasBegun && !hasAgentWorkedSinceApproval())
            if (changed?.isEmpty == true) {
                approved(now, scope)
                return true
            }
            if (hasBegun && changedMeanwhile.isEmpty()) changedMeanwhile = changed?.all.orEmpty()
            val request = RunRequest(ids.incrementAndGet(), origin, changed?.all?.size, changedMeanwhile, isBuildOnly, changed?.uncovered.orEmpty(), changed?.unread.orEmpty())
            if (!ask(request, mustBeAtWork)) return false
            // What can't be compared was allowed as such just now, and would be asked about for ever.
            val meanwhile = changesBetween(Baselines(now), moment(), scope, isAllowedAsSuch = true)
            if (meanwhile?.isEmpty == true) {
                approved(now, scope)
                return true
            }
            changedMeanwhile = meanwhile?.all.orEmpty()
        }
    }

    /**
     * Whether what an outside client asks to run would run code that waits for the user's approval since a turn of the
     * assistant ([needsApproval]). The client is told so rather than the user asked, who may not be looking at Kubriko
     * Creator. Its own permission prompts cover its tools, so while nothing of the assistant's waits, it runs what it wants.
     */
    private suspend fun waitsForUser(isBuildOnly: Boolean): Boolean {
        if (!needsApproval.value) return false
        val now = moment()
        return unapprovedAt(now, scopeOf(isBuildOnly, now))?.isEmpty != true
    }

    private suspend fun scopeOf(isBuildOnly: Boolean, now: Moment) = when {
        !isBuildOnly -> Scope.RUN
        now.files != null && withContext(context.ioDispatcher) { BuildFiles(context.project.rootDirectory).runModules(now.files.paths + now.files.unreadPaths) } -> Scope.BUILD_WITH_MODULES
        else -> Scope.BUILD
    }

    private fun hasBaselines() = synchronized(lock) { baselines != null }

    /**
     * What an agent changed by [now] that the user hasn't allowed to run, or null if that can't be told.
     */
    private suspend fun unapprovedAt(now: Moment, scope: Scope = Scope.RUN, isAllowedAsSuch: Boolean = false): Changes? =
        synchronized(lock) { baselines }?.let { changesBetween(it, now, scope, isAllowedAsSuch) }

    /**
     * Whether an agent may have written anything since the user last allowed the project to run, as far as that is known
     * without comparing files.
     */
    private fun hasAgentWorkedSinceApproval() = synchronized(lock) { baselines }?.let { hasAgentWorkedSince(it.code) } == true

    private fun hasAgentWorkedSince(moment: Moment) = work.hasGoneOnSince(moment.work) ||
        context.scenes.ownWrites.writersSince(moment.generation).values.any { writers -> writers.any { it != OwnWrites.USER && it != OwnWrites.CREATOR } }

    /**
     * What an agent changed between [from] and [now], or null if that can't be told.
     *
     * @param isAllowedAsSuch Whether what can't be compared, all the files or a folder that can't be listed, doesn't count,
     *   since the user allowed it at [from].
     */
    private suspend fun changesBetween(from: Baselines, now: Moment, scope: Scope, isAllowedAsSuch: Boolean = false): Changes? {
        val edit = (if (scope == Scope.RUN) from.code else from.build).edit
        val buildFrom = from.build.files
        val codeFrom = when (scope) {
            Scope.RUN -> from.code
            Scope.BUILD -> from.build
            Scope.BUILD_WITH_MODULES -> from.builtModules
        }.files
        if (buildFrom == null || codeFrom == null) return if (isAllowedAsSuch) Changes(covered = emptyList(), uncovered = uncoveredSince(edit)) else null
        val files = now.files ?: return null
        return withContext(context.ioDispatcher) {
            val buildNow = context.checkpoints.comparable(files, buildFrom) ?: return@withContext null
            val codeNow = if (codeFrom === buildFrom) buildNow else context.checkpoints.comparable(files, codeFrom) ?: return@withContext null
            val buildFiles = BuildFiles(context.project.rootDirectory)
            val (changedBuild, others) = context.agentChangesBetween(buildFrom, buildNow).partition { it in buildFiles }
            val changedCode = when {
                scope == Scope.BUILD -> emptyList()
                codeFrom === buildFrom -> others
                else -> context.agentChangesBetween(codeFrom, codeNow).filter { it !in buildFiles }
            }
            val unread = buildFrom.unreadChangesUntil(buildNow) + codeFrom.unreadChangesUntil(codeNow) + if (isAllowedAsSuch) emptySet<String>() else codeNow.unknownPaths
            Changes(changedBuild + changedCode, uncoveredSince(edit), unread.distinct().filter { PageNaming.nameOf(it) == null })
        }
    }

    private suspend fun uncoveredSince(edit: Long) = withContext(context.ioDispatcher) { uncoveredEdits.since(edit) }

    /**
     * Shows [request], and returns the user's answer.
     *
     * @param mustBeAtWork Whether it is declined without asking once its conversation is no longer at work ([AgentWork]):
     *   whatever ends a turn or a conversation has declined its requests by then ([declineAll]), so nothing would take this
     *   one away.
     */
    private suspend fun ask(request: RunRequest, mustBeAtWork: Boolean): Boolean {
        val pending = Pending(request, CompletableDeferred())
        synchronized(lock) {
            if (mustBeAtWork && !work.isGoingOnIn(request.origin.conversationId)) return false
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
     * Declines the run requests of the conversation [conversationId], whose turn runs no more, since an agent whose process
     * ended never cancels its calls, and allowing one later would run the game for nobody.
     */
    private fun declineAll(conversationId: String) {
        val declined = waiting.filter { it.request.origin.conversationId == conversationId }
        waiting -= declined.toSet()
        publishRequests()
        declined.forEach { it.answer.complete(false) }
    }

    /**
     * Approves the project as it is now, which the user is about to run: their own Play, or the Scene's Reload. Does
     * nothing before any turn, so playing a project no agent worked on keeps no checkpoint.
     */
    public suspend fun approveCurrent() {
        if (hasBaselines()) approved(moment())
    }

    /**
     * Notes that an agent says it edits the files at [paths] itself, during a turn or after it.
     */
    internal fun noteEdits(paths: Collection<String>) {
        if (!hasBaselines()) return
        uncoveredEdits.note(paths)
        work.onEdits()
    }

    /**
     * Whether an agent changed anything since the last approval, or that can't be told, whatever [needsApproval] says while
     * a turn runs: what the user allowed a moment ago may have changed again before it runs. Reads the disk.
     */
    public suspend fun hasUnapprovedChanges(): Boolean {
        val approved = synchronized(lock) { baselines }?.code ?: return false
        // Allowed without knowing any of the files, so nothing shows what a game already playing would get.
        if (approved.files == null) return true
        val now = moment()
        return unapprovedAt(now, isAllowedAsSuch = !hasAgentWorkedSince(approved))?.isEmpty != true
    }

    /**
     * Notes that a turn of the conversation [conversationId] began at [revision], with the files as they were then
     * ([before]; null if they couldn't be kept).
     *
     * @return The files that waited for the user's approval already, which undoing the turn leaves waiting, or null if that
     *   can't be told.
     */
    internal suspend fun onTurnBegun(conversationId: String, revision: Int, before: FileCheckpoint?): Set<String>? {
        val now = momentOf(before)
        synchronized(lock) {
            if (baselines == null) baselines = Baselines(now)
        }
        val unapproved = unapprovedAt(now)?.takeIf { it.unread.isEmpty() }?.covered?.toSet()
        synchronized(lock) {
            work.onTurnBegun(conversationId, revision)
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
     * Notes that the turn that began at [revision] runs no more, leaving what it changed to approve as it was, and taking
     * back what it asked to run.
     */
    internal fun onTurnLeft(conversationId: String, revision: Int): Unit = synchronized(lock) {
        work.onTurnLeft(conversationId, revision)
        declineAll(conversationId)
        publishNeedsApproval()
    }

    /**
     * Notes that the conversation [conversationId] ended, so none of its turns runs any more.
     */
    internal fun onConversationForgotten(conversationId: String): Unit = synchronized(lock) {
        // What a call that never ended changed was compared by nobody.
        if (work.forget(conversationId)) noteUncompared()
        declineAll(conversationId)
        publishNeedsApproval()
    }

    /**
     * Compares the files at [now] (taken now if null and possible) with the last approval, after they were put back or a
     * turn ended, so that nothing is left to approve once only the user's changes are left. Files compared later already
     * are compared as they are now instead, since an agent may have changed them in between.
     */
    internal suspend fun recheck(now: FileCheckpoint? = null) {
        if (!hasBaselines()) return
        val moment = momentOf(now)
        val hasChanges = unapprovedAt(moment)?.isEmpty != true
        if (!synchronized(lock) { noteCompared(moment, hasChanges) }) recheck()
    }

    /**
     * Notes whether the files at [now] hold anything to approve, returning false if they hold nothing, but files at a later
     * moment were compared already, which may.
     */
    private fun noteCompared(now: Moment, hasChanges: Boolean): Boolean {
        val order = now.files?.order ?: lastCompared
        if (!hasChanges && (order < lastCompared || now.work < lastUncompared)) return false
        lastCompared = maxOf(order, lastCompared)
        hasAgentChanges = hasChanges
        publishNeedsApproval()
        return true
    }

    private fun noteUncompared() {
        lastUncompared = work.count
        hasAgentChanges = true
    }

    /**
     * Notes that the tool call [callId] of the conversation [conversationId] works on the files, those at [paths] among them,
     * with no turn running: what it changes waits for the user's approval from now on, and once the call [isOver] only if it
     * changed anything, or what it changed couldn't be compared. Whatever else is compared or approved meanwhile tells
     * nothing of what it still changes.
     */
    internal suspend fun onLateWork(conversationId: String, callId: String, paths: Collection<String>, isOver: Boolean) {
        if (!hasBaselines()) return
        synchronized(lock) {
            work.onLateCallBegun(conversationId, callId)
            publishNeedsApproval()
        }
        if (!isOver) return uncoveredEdits.note(paths)
        var isCompared = false
        try {
            uncoveredEdits.note(paths)
            recheck()
            isCompared = true
        } finally {
            synchronized(lock) {
                work.onLateCallEnded(conversationId, callId)
                if (!isCompared) noteUncompared()
                publishNeedsApproval()
            }
        }
    }

    /**
     * Makes [now] what later changes are compared with. Where not even the files could be listed, everything goes on waiting
     * for the user: only the run they allowed goes on.
     */
    private suspend fun approved(now: Moment, scope: Scope = Scope.RUN) {
        val isCompared = synchronized(lock) {
            baselines = baselines?.with(now, scope) ?: Baselines(now)
            if (scope == Scope.RUN) uncoveredEdits.forgetUntil(now.edit)
            scope == Scope.RUN && noteCompared(now, hasChanges = now.files == null)
        }
        if (!isCompared) recheck(now.files.takeIf { scope != Scope.RUN })
    }

    private suspend fun moment(): Moment = momentOf(null)

    /**
     * The files at [files], a checkpoint taken before, or as they are if it is null.
     */
    private suspend fun momentOf(files: FileCheckpoint?): Moment {
        // Read first, so that what is done while the files are kept counts as done later.
        val edit = uncoveredEdits.latest
        val count = work.count
        val generation = context.scenes.ownWrites.generation
        // Nothing tells how much of the work a checkpoint taken before missed, so all of it counts as done later.
        return if (files == null) Moment(checkpoint(), edit, count, generation) else Moment(files.forComparing(), edit, work = 0, files.ownWritesGeneration)
    }

    private suspend fun checkpoint(): FileCheckpoint? = changes.withLock {
        context.blockTypes?.awaitWrites()
        withContext(context.ioDispatcher) { context.checkpoints.takeForComparing() }
    }

    private fun publishRequests() {
        _requests.value = waiting.map { it.request }
    }

    private fun publishNeedsApproval() {
        _needsApproval.value = work.isGoingOn || hasAgentChanges
    }
}
