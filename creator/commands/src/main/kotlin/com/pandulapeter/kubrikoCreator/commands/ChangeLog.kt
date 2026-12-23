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
 * The project's revision, raised by every change a command makes (undoing and redoing included), and the newest of
 * those changes, so that the assistant can tell an agent what changed between two of its turns. Consecutive changes that
 * read the same (typing into one field) are kept as one, at the newest's revision, so that they push out no other.
 */
public class ChangeLog(
    private val capacity: Int = CAPACITY,
) {
    private val records = ArrayDeque<ChangeRecord>()

    /**
     * The revisions of the records dropped to stay within [capacity], ascending.
     */
    private val droppedRevisions = ArrayList<Int>()

    /**
     * The revision after the newest change: 0 before any.
     */
    @Volatile
    public var revision: Int = 0
        private set

    @Synchronized
    public fun record(commandName: String, target: CommandTarget?, origin: AiStepOrigin? = null, isByAi: Boolean = false, step: ChangeRecord.Step? = null): Int {
        revision += 1
        val record = ChangeRecord(revision, commandName, target, origin, isByAi, step)
        if (records.lastOrNull()?.copy(revision = revision) == record) records.removeLast()
        records.addLast(record)
        if (records.size > capacity) droppedRevisions += records.removeFirst().revision
        return revision
    }

    /**
     * The changes made after [revision] that are still kept, oldest first.
     */
    @Synchronized
    public fun since(revision: Int): List<ChangeRecord> = records.filter { it.revision > revision }

    /**
     * The newest change of the type [name] an AI client, an undo, or a redo made after the revision [since], or null if there
     * was none.
     */
    @Synchronized
    internal fun newestOfOthers(name: String, since: Int): ChangeRecord? =
        records.lastOrNull { it.revision > since && (it.isByAi || it.step != null) && (it.target as? CommandTarget.BlockType)?.name == name }

    /**
     * How many changes made after [revision] are no longer kept, consecutive ones that read the same counted once.
     */
    @Synchronized
    internal fun droppedSince(revision: Int): Int = droppedRevisions.size - droppedRevisions.binarySearch { if (it > revision) 1 else -1 }.inv()

    private companion object {
        const val CAPACITY = 1000
    }
}
