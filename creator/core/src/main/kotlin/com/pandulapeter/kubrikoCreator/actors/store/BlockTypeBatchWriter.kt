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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFileChanges
import kotlinx.coroutines.CancellationException

/**
 * The part of [BlockTypesController]'s writing that touches the disk, called off the main thread.
 */
internal class BlockTypeBatchWriter(
    private val repository: BlockTypeRepository,
    private val syncBuildFiles: () -> KubrikoBuildFileChanges?,
) {

    /**
     * Writes [batch] in order, each as the writers that queued it, stopping at the first write that fails, and regenerates
     * the code from [types] and [customEvents] once all are written, as all of them, unless [unregenerated] stands in for
     * the regeneration. A write whose file can't be read is left out, with the later ones of its subject and the delete of
     * its old name, and so is the regeneration then.
     */
    fun write(batch: List<PendingWrite>, types: List<BlockTypeDefinition>, customEvents: List<CustomEventDefinition>, unregenerated: RegeneratedCode?): BatchResult =
        attempt(batch, types, customEvents, unregenerated).copy(overwritten = repository.takeOverwritten())

    private fun attempt(batch: List<PendingWrite>, types: List<BlockTypeDefinition>, customEvents: List<CustomEventDefinition>, unregenerated: RegeneratedCode?): BatchResult {
        val refused = LinkedHashMap<FailedWrite.Subject, UnreadableDefinitionException>()
        batch.forEachIndexed { index, write ->
            if (write.isLeftOutWith(refused)) return@forEachIndexed
            try {
                repository.writingAs(write.writers) {
                    when (write) {
                        is PendingWrite.Save -> repository.save(write.definition, write.isReplacing)
                        is PendingWrite.Delete -> repository.delete(write.name)
                        is PendingWrite.RenameCase -> repository.renameCase(write.kind, write.oldName, write.newName)
                        is PendingWrite.SaveProjectBlock -> repository.saveProjectBlock(write.block)
                        is PendingWrite.DeleteProjectBlock -> repository.deleteProjectBlock(write.name)
                        is PendingWrite.SaveCustomEvent -> repository.saveCustomEvent(write.event)
                        is PendingWrite.DeleteCustomEvent -> repository.deleteCustomEvent(write.name)
                        is PendingWrite.CreateFolder -> repository.createFolder(write.kind, write.path)
                        is PendingWrite.DeleteFolder -> repository.deleteFolder(write.kind, write.path)
                        PendingWrite.Regenerate, is PendingWrite.Overwrite -> Unit
                    }
                }
            } catch (exception: UnreadableDefinitionException) {
                refused[checkNotNull(write.subject)] = exception
            } catch (exception: Throwable) {
                if (exception is CancellationException) throw exception
                return BatchResult(writtenCount = index, failure = BatchFailure(write, exception), refused = refused)
            }
        }
        if (refused.isNotEmpty()) return BatchResult(writtenCount = batch.size, refused = refused)
        if (unregenerated != null) return BatchResult(writtenCount = batch.size, regenerated = unregenerated)
        return try {
            val regenerated = repository.writingAs(batch.flatMapTo(HashSet()) { it.writers }) {
                repository.regenerate(types, overwriting = batch.filterIsInstance<PendingWrite.Overwrite>().mapTo(mutableSetOf()) { it.name }, customEvents = customEvents)
            }
            BatchResult(writtenCount = batch.size, regenerated = regenerated, buildFileChanges = syncBuildFiles())
        } catch (exception: Throwable) {
            if (exception is CancellationException) throw exception
            BatchResult(writtenCount = batch.size, failure = BatchFailure(write = null, exception = exception))
        }
    }
}

/**
 * How a batch of writes went: how many of its writes are dealt with, what failed or the regeneration that followed, and
 * the subjects whose writes were left out for good ([refused]), since their files can't be read.
 *
 * @param overwritten The changes made outside Kubriko Creator that the writes took the place of.
 */
internal data class BatchResult(
    val writtenCount: Int,
    val failure: BatchFailure? = null,
    val regenerated: RegeneratedCode? = null,
    val buildFileChanges: KubrikoBuildFileChanges? = null,
    val refused: Map<FailedWrite.Subject, UnreadableDefinitionException> = emptyMap(),
    val overwritten: List<OverwrittenDefinition> = emptyList(),
) {

    /**
     * What of [batch] has to be written again after it failed: the writes from the failing one on, and the
     * [PendingWrite.Overwrite]s and the regeneration the failure skipped.
     */
    fun unwrittenPartOf(batch: List<PendingWrite>) = buildList {
        addAll(batch.take(writtenCount).filterIsInstance<PendingWrite.Overwrite>())
        addAll(batch.drop(writtenCount).filterNot { it.isLeftOutWith(refused) })
        if (failure?.write == null) add(PendingWrite.Regenerate)
    }
}

/**
 * The write of a batch that failed, or a null [write] when the regeneration after it did.
 */
internal class BatchFailure(
    val write: PendingWrite?,
    val exception: Throwable,
)
