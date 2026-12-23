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

/**
 * How many undo steps the history keeps at most.
 */
internal const val HISTORY_SIZE = 200

/**
 * About how many bytes the undo steps the history keeps may hold together ([HistoryEntry.retainedBytes]), since a step
 * may hold whole files: a sprite edit keeps the whole image it replaced.
 */
internal const val HISTORY_BYTES: Long = 64L * 1024 * 1024

/**
 * These steps, oldest first, without the oldest beyond [HISTORY_SIZE] or [maximumBytes]; the newest is kept however large.
 */
internal fun List<HistoryEntry>.withinBudget(maximumBytes: Long): List<HistoryEntry> {
    var bytes = 0L
    var kept = 0
    for (index in lastIndex downTo maxOf(0, size - HISTORY_SIZE)) {
        bytes += this[index].retainedBytes
        if (kept > 0 && bytes > maximumBytes) break
        kept += 1
    }
    return if (kept == size) this else takeLast(kept)
}

/**
 * [this] history with its undoable steps [withinBudget] and its redoable ones within what those leave of [maximumBytes],
 * so that undoing and redoing, which can make a step hold more than it did (both the old and the new content), never
 * keeps more than the budget; the next step to redo is kept however large.
 */
internal fun CommandHistory.withinBudget(maximumBytes: Long): CommandHistory {
    val undoable = undoable.withinBudget(maximumBytes)
    val redoable = redoable.withinBudget(maximumBytes - undoable.sumOf { it.retainedBytes })
    return if (undoable === this.undoable && redoable === this.redoable) this else CommandHistory(undoable, redoable)
}

/**
 * About how many bytes [content] (a text, or definitions and values, which say all they hold as text) keeps in memory.
 */
internal fun retainedBytesOf(content: Any): Long = content.toString().length * BYTES_PER_CHARACTER

private const val BYTES_PER_CHARACTER = 2L
