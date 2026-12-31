/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.FolderedKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/**
 * The changes [BlockTypesController] hasn't written yet, in order, and how far writing them got. Used on its scope's
 * thread alone.
 */
internal class WriteQueue {
    private val pending = ArrayList<PendingWrite>()

    /**
     * The batch being written, which counts as unwritten until it is [finish]ed.
     */
    private var inFlight = emptyList<PendingWrite>()
    val hasUnwritten get() = pending.isNotEmpty() || inFlight.isNotEmpty()

    /**
     * Whether a change still to be taken concerns a file, rather than only the regeneration.
     */
    val hasPendingFileChanges get() = pending.any { it.subject != null }
    private var havePendingTypesChanged = false

    /**
     * Raised for every queued write; a batch covers every generation up to the one current when it was taken.
     */
    private var queuedGeneration = 0L
    private val attemptedGeneration = MutableStateFlow(0L)
    private var writtenGeneration = 0L
    private val _unwrittenCount = MutableStateFlow(0)

    /**
     * How many queued writes aren't on disk yet, the failed and the one being written included.
     */
    val unwrittenCount: StateFlow<Int> = _unwrittenCount.asStateFlow()

    fun add(write: PendingWrite, haveTypesChanged: Boolean) {
        pending += write
        if (haveTypesChanged) havePendingTypesChanged = true
        queuedGeneration++
        updateUnwrittenCount()
    }

    /**
     * Every change queued so far as one batch, which has to be [finish]ed, or null when there is none.
     */
    fun take(): Batch? {
        if (pending.isEmpty()) return null
        val batch = Batch(PendingWrite.withoutOverwrittenSaves(pending.toList()), havePendingTypesChanged, queuedGeneration)
        pending.clear()
        havePendingTypesChanged = false
        inFlight = batch.writes
        return batch
    }

    /**
     * [result] of writing [batch] with what was queued since and can't be made for the same reason left out too, which is
     * taken off the queue, and with it what the batch hasn't written of the same subjects, which would otherwise be made
     * after the newer writes when those can't be kept.
     */
    fun leaveOutQueuedSince(batch: Batch, result: BatchResult): BatchResult {
        val refused = LeftOutWrites.subjectsOf(batch.writes + pending, result.refused)
        val leftOutOfBatch = batch.writes.filterIndexed { index, write -> write.subject in result.refused || (index >= result.writtenCount && write.subject in refused) }
        val queuedSince = pending.filter { it.subject in refused }
        pending.removeAll { it.subject in refused }
        return result.copy(refused = refused, leftOut = leftOutOfBatch + queuedSince)
    }

    /**
     * Takes how writing [batch] went, queuing again, before everything queued since, what failed; [result] is null when it
     * was cancelled.
     */
    fun finish(batch: Batch, result: BatchResult?) {
        inFlight = emptyList()
        if (result?.failure != null) {
            pending.addAll(0, result.unwrittenPartOf(batch.writes))
            havePendingTypesChanged = havePendingTypesChanged || batch.haveTypesChanged
        } else if (result != null && result.refused.isEmpty()) {
            writtenGeneration = batch.generation
        }
        updateUnwrittenCount()
        attemptedGeneration.value = if (pending.isEmpty()) queuedGeneration else batch.generation
    }

    /**
     * Returns once every change queued so far was written, or writing them failed; whether they are all on disk.
     */
    suspend fun awaitAttempted(): Boolean {
        val wanted = queuedGeneration
        attemptedGeneration.first { it >= wanted }
        return writtenGeneration >= wanted
    }

    /**
     * Returns once no change is left to write, however many times a failed one has to be tried again.
     */
    suspend fun awaitEmpty() {
        _unwrittenCount.first { it == 0 }
    }

    /**
     * The types, and the paths of the project-wide definitions, whose changes aren't on disk yet, sorted.
     */
    fun unsavedNames() = (inFlight + pending).groupBy { it.subject }.mapNotNull { (subject, writes) ->
        when (subject) {
            is FailedWrite.Subject.Type -> subject.name
            is FailedWrite.Subject.Definition -> writes.firstNotNullOfOrNull { it.definitionPath } ?: subject.kind.pathOf(subject.name)
            else -> null
        }
    }.distinct().sorted()

    /**
     * The folders of [kind] that are to be deleted, which may still be on disk.
     */
    fun foldersToDelete(kind: FolderedKind): Set<String> = (inFlight + pending).filterIsInstance<PendingWrite.DeleteFolder>().filter { it.kind == kind }.mapTo(HashSet()) { it.path }

    private fun updateUnwrittenCount() {
        _unwrittenCount.value = pending.size + inFlight.size
    }

    /**
     * Changes written together.
     */
    class Batch(val writes: List<PendingWrite>, val haveTypesChanged: Boolean, val generation: Long)
}
