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
     * Notes that a change was made to what held [before], so that the steps made when it did still apply.
     */
    suspend fun onContentChanged(before: Map<CommandTarget, Int?>) {
        if (before.isEmpty()) return
        val after = context.contentHashesOf(before.keys)
        current = current.withContentHashesChanged(before, after)
    }

    /**
     * Records [change] as the newest step, together with the one before it if they are one ([Invocation.mergesWith]). Nothing
     * is left to redo then.
     */
    suspend fun record(change: HistoryEntry) {
        val entry = withContentHashes(change)
        val undoable = current.undoable
        val previous = undoable.lastOrNull()
        val steps = if (previous != null && current.redoable.isEmpty() && previous.conversationId == entry.conversationId && previous.isByAi == entry.isByAi && previous.mergePart == entry.mergePart && previous.reapply.mergesWith(entry.reapply)) {
            undoable.dropLast(1) + entry.copy(revert = previous.revert, contentHashes = previous.contentHashes + entry.contentHashes)
        } else {
            undoable + entry
        }
        current = CommandHistory(undoable = steps.withinBudget(bytes))
    }

    /**
     * [entry] with what everything it touches holds now, which tells an outside change since ([changedOutside]).
     */
    suspend fun withContentHashes(entry: HistoryEntry): HistoryEntry {
        val hashes = context.contentHashesOf(withContext(context.ioDispatcher) { entry.revert.targets(context) + entry.reapply.targets(context) })
        return entry.copy(contentHashes = hashes.mapNotNull { (target, hash) -> hash?.let { target to it } }.toMap())
    }

    /**
     * The name of the type, Scene, or file [entry] touches that changed since it was made or stepped, if one did. One that can't
     * be read right now isn't taken for changed.
     */
    suspend fun changedOutside(entry: HistoryEntry): String? {
        if (entry.contentHashes.isEmpty()) return null
        val current = context.contentHashesOf(entry.contentHashes.keys)
        val changed = entry.contentHashes.entries.firstOrNull { (target, hash) -> current[target].let { it != null && it != hash } }?.key
        return when (changed) {
            is CommandTarget.BlockType -> changed.name
            is CommandTarget.Scene -> changed.name
            is CommandTarget.SceneDescription -> changed.name
            is CommandTarget.Page -> changed.name
            is CommandTarget.Document -> changed.path
            is CommandTarget.File -> changed.path
            is CommandTarget.CustomEvent -> changed.name
            CommandTarget.VersionControl, CommandTarget.Game, CommandTarget.Project, null -> null
        }
    }
}
