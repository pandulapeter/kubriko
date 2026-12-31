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
 * What can be undone and redone, newest last.
 */
public data class CommandHistory(
    val undoable: List<HistoryEntry> = emptyList(),
    val redoable: List<HistoryEntry> = emptyList(),
) {
    val nextUndoCommandName: String? get() = undoable.lastOrNull()?.commandName

    val nextRedoCommandName: String? get() = redoable.lastOrNull()?.commandName

    /**
     * [this] with the steps made when what they touch had the content hashes [before] taken for made at [after]. The
     * others are kept as they are, since a copy measures again what it holds.
     */
    internal fun withContentHashesChanged(before: Map<CommandTarget, Int?>, after: Map<CommandTarget, Int?>): CommandHistory {
        val changed = before.filter { (target, hash) -> hash != null && after[target].let { it != null && it != hash } }
        if (changed.isEmpty()) return this
        fun Map<CommandTarget, Int>.changed() = mapValues { (target, hash) -> after[target]?.takeIf { hash == changed[target] } ?: hash }
        fun Map<CommandTarget, Int>.isChanged() = any { (target, hash) -> hash == changed[target] }
        fun List<HistoryEntry>.changed() = map { entry ->
            if (entry.contentHashes.isChanged() || entry.contentHashesBefore.isChanged()) {
                entry.copy(contentHashes = entry.contentHashes.changed(), contentHashesBefore = entry.contentHashesBefore.changed())
            } else {
                entry
            }
        }
        return CommandHistory(undoable.changed(), redoable.changed())
    }
}
