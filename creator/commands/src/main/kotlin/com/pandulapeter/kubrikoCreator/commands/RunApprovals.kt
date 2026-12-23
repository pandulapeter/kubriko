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

import com.pandulapeter.kubrikoCreator.commands.RunMoments.Baselines
import com.pandulapeter.kubrikoCreator.commands.RunMoments.Changes
import com.pandulapeter.kubrikoCreator.commands.RunMoments.Moment
import com.pandulapeter.kubrikoCreator.commands.RunMoments.Scope
import com.pandulapeter.kubrikoCreator.foundation.ConflatedRefresh
import com.pandulapeter.kubrikoCreator.project.BuildFiles
import com.pandulapeter.kubrikoCreator.project.FileCheckpoint
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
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
 * @param scope Where what a task left in the background changed is compared once it ended.
 */
public class RunApprovals internal constructor(
    private val context: CommandContext,
    changes: Mutex,
    scope: CoroutineScope,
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
     * @param isAnyTaskSilent Whether a task an agent left in the background may still run ([mustCompare]), so that what the
     *   user changed outside Kubriko Creator counts among what changed.
     */
    public data class RunRequest(
        val id: Long,
        val origin: AiStepOrigin,
        val changedCount: Int?,
        val changedMeanwhile: List<String> = emptyList(),
        val isBuildOnly: Boolean = false,
        val uncovered: List<String> = emptyList(),
        val unread: List<String> = emptyList(),
        val isAnyTaskSilent: Boolean = false,
    )

    private class Pending(
        val request: RunRequest,
        val answer: CompletableDeferred<Boolean>,
    )

    /**
     * Null before any turn, since no agent changed anything since the project was opened, which runs what it holds.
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
    private val moments = RunMoments(context, changes, work, uncoveredEdits)
    private val lateComparison = ConflatedRefresh(scope) { recheck() }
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
    private val _isAgentAtWork = MutableStateFlow(false)

    /**
     * Whether a turn of the assistant runs, or a task one left in the background, so that more may change any moment.
     */
    public val isAgentAtWork: StateFlow<Boolean> = _isAgentAtWork.asStateFlow()

    /**
     * Why [command] may not run for [origin] (null for an outside client), or null if it may, which is asked before it begins
     * and, once it [hasBegun], before the project it built runs ([permissionOf]).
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
     * What the project [command] built runs with for [origin], as [reject] tells.
     */
    internal fun permissionOf(command: ActionCommand<*>, origin: AiStepOrigin?) = CommandRunPermission(
        isAllowed = { mayGoOn(isBuildOnly = !command.runsProjectCode, origin) },
        reject = { reject(command, origin, hasBegun = true) },
    )

    /**
     * Whether a run that began for [origin] may go on without asking anybody.
     */
    private suspend fun mayGoOn(isBuildOnly: Boolean, origin: AiStepOrigin?): Boolean {
        if (origin == null) return !waitsForUser(isBuildOnly)
        if (!hasBaselines()) return true
        val now = moments.now()
        val scope = moments.scopeOf(isBuildOnly, now)
        val isUnchanged = unapprovedAt(now, scope)?.isEmpty == true
        if (isUnchanged) approved(now, scope)
        return isUnchanged
    }

    /**
     * Returns whether the project's code may run for [origin]: at once when no agent changed anything since the last
     * approval, otherwise once the user answers. What an agent changes while the question is open isn't covered by its
     * answer, so it is asked about in turn. A cancelled caller takes its request away. When something can't be compared, it
     * asks, and once more when the project is built if an agent wrote something in between ([RunMoments.hasAgentWrittenSince]).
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
            val now = moments.now()
            val scope = moments.scopeOf(isBuildOnly, now)
            val changed = unapprovedAt(now, scope, isAskedAnew = !hasBegun)
            if (changed?.isEmpty == true) {
                approved(now, scope)
                return true
            }
            if (hasBegun && changedMeanwhile.isEmpty()) changedMeanwhile = changed?.all.orEmpty()
            val request = RunRequest(
                id = ids.incrementAndGet(),
                origin = origin,
                changedCount = changed?.all?.size,
                changedMeanwhile = changedMeanwhile,
                isBuildOnly = isBuildOnly,
                uncovered = changed?.uncovered.orEmpty(),
                unread = changed?.unread.orEmpty(),
                isAnyTaskSilent = work.isAnyLateCallSilent,
            )
            if (!ask(request, mustBeAtWork)) return false
            // What can't be compared was allowed as such just now, and would be asked about for ever.
            val meanwhile = moments.changesBetween(Baselines(now), moments.now(), scope, isAllowedAsSuch = true)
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
        if (!mustCompare) return false
        val now = moments.now()
        return unapprovedAt(now, moments.scopeOf(isBuildOnly, now))?.isEmpty != true
    }

    /**
     * Whether what runs has to be compared with what the user last allowed ([unapprovedChanges]): while something may wait
     * for them ([needsApproval]), and while a task an agent left in the background went silent, which nothing else would
     * ever tell apart from one that ended, however often the user allowed what it changed so far. Otherwise what changed is the user's own, whatever they edited it with.
     */
    public val mustCompare: Boolean get() = needsApproval.value || work.isAnyLateCallSilent

    /**
     * Whether an agent worked since the project was opened, without which there is nothing to compare or approve.
     */
    public val hasAgentWorked: Boolean get() = hasBaselines()

    private fun hasBaselines() = synchronized(lock) { baselines != null }

    /**
     * What an agent changed by [now] that the user hasn't allowed to run, or null if that can't be told. What can't be read
     * doesn't count once the user allowed what [scope] runs as such, until an agent is known to have written something since.
     *
     * @param isAskedAnew Whether it counts even so, as each run of an agent's is asked about on its own.
     */
    private suspend fun unapprovedAt(now: Moment, scope: Scope = Scope.RUN, isAskedAnew: Boolean = false): Changes? {
        val baselines = synchronized(lock) { baselines } ?: return null
        val isAllowedAsSuch = !isAskedAnew && baselines.of(scope).let { it.isApproved && !moments.hasAgentWrittenSince(it) }
        return moments.changesBetween(baselines, now, scope, isAllowedAsSuch)
    }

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
        if (hasBaselines()) approved(moments.now())
    }

    /**
     * Notes that an agent says it edits the files at [paths] itself, during a turn or after it.
     */
    internal fun noteEdits(paths: Collection<String>) {
        if (!hasBaselines() || paths.isEmpty()) return
        uncoveredEdits.note(paths)
        work.onEdits()
    }

    /**
     * What an agent changed since the last approval, whatever [needsApproval] says while a turn runs: what the user allowed a
     * moment ago may have changed again before it runs. What can't be told counts only until the user allows it, and again
     * once an agent wrote something after that, so that allowing it is never in vain. What is found waits for the user
     * from then on ([needsApproval]). Reads the disk.
     */
    public suspend fun unapprovedChanges(): UnapprovedChanges {
        if (!hasBaselines()) return UnapprovedChanges.NONE
        val changed = compared(Scope.RUN)
        return when {
            changed?.isEmpty == true -> UnapprovedChanges.NONE
            changed?.all.isNullOrEmpty() -> UnapprovedChanges.UNKNOWN
            else -> UnapprovedChanges.FOUND
        }
    }

    /**
     * Whether an agent is known to have changed a build file ([BuildFiles]), even one no checkpoint holds, since the user last
     * allowed what a build runs. What is found waits for the user as in [unapprovedChanges]. Reads the disk.
     */
    public suspend fun areBuildFilesChanged(): Boolean {
        if (!hasBaselines()) return false
        val changed = compared(Scope.BUILD)?.all.orEmpty()
        return changed.isNotEmpty() && withContext(context.ioDispatcher) {
            val buildFiles = BuildFiles(context.project.rootDirectory)
            changed.any { it in buildFiles }
        }
    }

    /**
     * What an agent changed until now of what [scope] runs, as [unapprovedAt] tells, noting that something waits if so.
     */
    private suspend fun compared(scope: Scope): Changes? {
        val now = moments.now()
        val changed = unapprovedAt(now, scope)
        // Noted unless the files were compared later already, since the user may have allowed them by then.
        if (changed?.isEmpty != true) synchronized(lock) { if ((now.files?.order ?: lastCompared) >= lastCompared) noteCompared(now, hasChanges = true) }
        return changed
    }

    /**
     * Notes that a turn of the conversation [conversationId] began at [revision], with the files as they were then
     * ([before]; null if they couldn't be kept).
     *
     * @return The files that waited for the user's approval already, which undoing the turn leaves waiting, or null if that
     *   can't be told.
     */
    internal suspend fun onTurnBegun(conversationId: String, revision: Int, before: FileCheckpoint?): Set<String>? {
        val now = moments.of(before)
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
     * kept), so a turn that changed nothing but the user's files leaves nothing to approve. What a call left in the
     * background changed until then is compared with it ([AgentWork.onTurnLeft]). What couldn't be compared, as when this
     * fails or is cancelled, waits for the user.
     */
    internal suspend fun onTurnEnded(conversationId: String, revision: Int, after: FileCheckpoint?) {
        var isCompared = false
        try {
            recheck(after)
            isCompared = true
        } finally {
            synchronized(lock) {
                if (!isCompared) noteUncompared()
                onTurnLeft(conversationId, revision)
            }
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
        if (work.forget(conversationId)) {
            noteUncompared()
            lateComparison.request()
        }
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
        val moment = moments.of(now)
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
     * changed anything, or what it changed couldn't be compared. The files are compared once the last such call ended,
     * without keeping the caller. Whatever else is compared or approved meanwhile tells nothing of what it still changes.
     */
    internal fun onLateWork(conversationId: String, callId: String, paths: Collection<String>, isOver: Boolean) {
        if (!hasBaselines()) return
        noteEdits(paths)
        synchronized(lock) {
            if (isOver) {
                work.onLateCallEnded(conversationId, callId)
                noteUncompared()
            } else {
                work.onLateCallHeardOf(conversationId, callId)
            }
            publishNeedsApproval()
        }
        if (isOver && !work.isLateCallRunning) lateComparison.request()
    }

    /**
     * Makes [now] what later changes are compared with. Where not even the files could be listed, everything goes on waiting
     * for the user: only the run they allowed goes on.
     */
    private suspend fun approved(now: Moment, scope: Scope = Scope.RUN) {
        val isCompared = synchronized(lock) {
            baselines = now.approved().let { baselines?.with(it, scope) ?: Baselines(it) }
            if (scope == Scope.RUN) uncoveredEdits.forgetUntil(now.edit)
            scope == Scope.RUN && noteCompared(now, hasChanges = now.files == null)
        }
        if (!isCompared) recheck(now.files.takeIf { scope != Scope.RUN })
    }

    private fun publishRequests() {
        _requests.value = waiting.map { it.request }
    }

    private fun publishNeedsApproval() {
        _needsApproval.value = work.isGoingOn || hasAgentChanges
        // Last, so that whoever waits for the work to end finds whether anything is left to approve.
        _isAgentAtWork.value = work.isGoingOn
    }
}
