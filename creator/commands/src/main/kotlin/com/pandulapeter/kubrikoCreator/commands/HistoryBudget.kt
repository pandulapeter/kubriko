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
