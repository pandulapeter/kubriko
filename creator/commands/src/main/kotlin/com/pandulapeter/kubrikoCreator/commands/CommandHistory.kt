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
     * [this] with the steps made when what they touch had the content hashes [before] taken for made at [after].
     */
    internal fun withContentHashesChanged(before: Map<CommandTarget, Int?>, after: Map<CommandTarget, Int?>): CommandHistory {
        fun Map<CommandTarget, Int>.changed() = mapValues { (target, hash) -> after[target]?.takeIf { hash == before[target] } ?: hash }
        fun List<HistoryEntry>.changed() = map { it.copy(contentHashes = it.contentHashes.changed(), contentHashesBefore = it.contentHashesBefore.changed()) }
        return CommandHistory(undoable.changed(), redoable.changed())
    }
}
