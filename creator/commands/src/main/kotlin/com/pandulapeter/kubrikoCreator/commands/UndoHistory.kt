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

import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.foundation.withoutAtomicWriteIds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Keeps the steps [CommandExecutor] can undo and redo: what each holds in memory within a budget, and what the things it
 * touches held after it, so that a step never overwrites what changed outside Kubriko Creator. Changed only while holding
 * the change lock.
 */
internal class UndoHistory(private val context: CommandContext) {
    private val _state = MutableStateFlow(CommandHistory())
    val state: StateFlow<CommandHistory> = _state.asStateFlow()
    var current by _state::value

    /**
     * How many bytes the undoable steps may hold together ([withinBudget]), lower in tests.
     */
    var bytes = HISTORY_BYTES

    /**
     * The step refused last when undone (true) and when redone (false), and why, until another change is recorded.
     */
    private val refused = HashMap<Boolean, Pair<HistoryEntry, Rejection>>()

    /**
     * Whether [entry], refused for [rejection] when undone ([isUndo]) or redone, stays the newest step: it may hold the only
     * copy of what was deleted, while what is in its way (another thing in its place, a file that can't be written) may be
     * cleared. Refused again for the same reason, about the same thing, it goes, since the older steps wait behind it.
     */
    fun keepsRefused(entry: HistoryEntry, isUndo: Boolean, rejection: Rejection): Boolean {
        val why = rejection.copy(arguments = rejection.arguments.map(String::withoutAtomicWriteIds))
        val isRefusedAgain = refused[isUndo]?.let { (step, last) -> step === entry && last == why } == true
        if (isRefusedAgain) refused -= isUndo else refused[isUndo] = entry to why
        return !isRefusedAgain
    }

    /**
     * Forgets the undoable steps the conversation [conversationId] made after [sinceRevision], up to and including
     * [untilRevision]: those touching the files at [paths], or all of them if null.
     */
    suspend fun forgetStepsOf(conversationId: String, sinceRevision: Int, untilRevision: Int, paths: Set<String>?) {
        val undoable = current.undoable
        val kept = withContext(context.ioDispatcher) {
            undoable.filterNot { step ->
                step.conversationId == conversationId && step.revision in (sinceRevision + 1)..untilRevision && (paths == null || step.touchesAnyOf(context, paths))
            }
        }
        current = current.copy(undoable = kept)
    }

    /**
     * Forgets the steps that touch the rewritten files at [paths], or every step when it isn't known which were (null).
     */
    suspend fun forgetStepsTouching(paths: Set<String>?) {
        current = paths?.let { withContext(context.ioDispatcher) { current.withoutStepsTouchingPaths(context, it) } } ?: CommandHistory()
    }

    /**
     * Notes that a change was made to what held [before], so that the steps made when it did still apply: the Blocks followed a
     * renamed function, or a step was undone or redone, which leaves the types calling such a function by its new name.
     */
    suspend fun onContentChanged(before: Map<CommandTarget, Int?>) {
        if (before.isEmpty()) return
        val after = context.contentHashesOf(before.keys)
        current = current.withContentHashesChanged(before, after)
    }

    /**
     * Records [change] as the newest step, together with the one before it if they are one ([Invocation.mergesWith]). Nothing
     * is left to redo then.
     *
     * @param before The types as they were before it.
     */
    suspend fun record(change: HistoryEntry, before: ProjectModel) {
        refused.clear()
        val entry = withContentHashes(change, before)
        val undoable = current.undoable
        val previous = undoable.lastOrNull()
        val steps = if (previous != null && current.redoable.isEmpty() && previous.conversationId == entry.conversationId && previous.isByAi == entry.isByAi && previous.mergePart == entry.mergePart && previous.reapply.mergesWith(entry.reapply)) {
            undoable.dropLast(1) + entry.copy(
                revert = previous.revert,
                contentHashes = previous.contentHashes + entry.contentHashes,
                contentHashesBefore = entry.contentHashesBefore + previous.contentHashesBefore,
            )
        } else {
            undoable + entry
        }
        current = CommandHistory(undoable = steps.withinBudget(bytes))
    }

    /**
     * [entry] with what everything it touches holds now, which tells an outside change since ([changedOutside]), and what its
     * types held [before] it.
     */
    suspend fun withContentHashes(entry: HistoryEntry, before: ProjectModel): HistoryEntry {
        val hashes = context.contentHashesOf(targetsOf(entry)).mapNotNull { (target, hash) -> hash?.let { target to it } }.toMap()
        val typeHashesBefore = buildMap<CommandTarget, Int> { hashes.keys.forEach { if (it is CommandTarget.BlockType) put(it, before[it.name].hashCode()) } }
        return entry.copy(contentHashes = hashes, contentHashesBefore = typeHashesBefore)
    }

    private suspend fun targetsOf(entry: HistoryEntry) = withContext(context.ioDispatcher) { entry.revert.targets(context) + entry.reapply.targets(context) }

    /**
     * Whether everything [entry] touches is as it was right after it was made or stepped, so that stepping it, which failed,
     * changed nothing: false also for what has no hash to tell by. A step half made can't be kept, since stepping it again
     * would take what it left for what was there before.
     */
    suspend fun isUntouched(entry: HistoryEntry): Boolean {
        val hashes = context.contentHashesOf(targetsOf(entry) + entry.contentHashes.keys)
        return hashes.isNotEmpty() && hashes.all { (target, hash) -> hash != null && hash == entry.contentHashes[target] }
    }

    /**
     * The type, Scene, or file [entry] touches that changed since it was made or stepped, if one did. One that can't be read
     * right now isn't taken for changed.
     */
    suspend fun changedOutside(entry: HistoryEntry): OutsideChange? {
        if (entry.contentHashes.isEmpty()) return null
        val current = context.contentHashesOf(entry.contentHashes.keys)
        val changed = entry.contentHashes.filter { (target, hash) -> current[target].let { it != null && it != hash } }
        val name = when (val target = changed.keys.firstOrNull()) {
            is CommandTarget.BlockType -> target.name
            is CommandTarget.Scene -> target.name
            is CommandTarget.SceneDescription -> target.name
            is CommandTarget.Page -> target.name
            is CommandTarget.Document -> target.path
            is CommandTarget.File -> target.path
            is CommandTarget.CastMember -> target.name
            is CommandTarget.CustomEvent -> target.name
            CommandTarget.VersionControl, CommandTarget.Game, CommandTarget.Project, null -> return null
        }
        return OutsideChange(name, isInTheWay = changed.values.all { it == GONE })
    }

    /**
     * That what is called [name] changed: only by being where the step left nothing, if it [isInTheWay], so that taking it
     * away again lets the step be made.
     */
    class OutsideChange(val name: String, val isInTheWay: Boolean)

    private companion object {
        /**
         * What a thing that isn't there hashes as ([CommandContext.contentHashesOf]).
         */
        const val GONE = 0
    }
}
