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
     * the code from [types] and [customEvents] once all are written, as all of them, over the changes made by hand to
     * [overwriting], unless [unregenerated] stands in for the regeneration. When the file of one can't be read, it is left out
     * with everything that belongs to it ([LeftOutWrites]), and so is the regeneration.
     */
    fun write(batch: List<PendingWrite>, types: List<BlockTypeDefinition>, customEvents: List<CustomEventDefinition>, overwriting: Set<String>, unregenerated: RegeneratedCode?): BatchResult =
        attempt(batch, types, customEvents, overwriting, unregenerated).copy(overwritten = repository.takeOverwritten())

    private fun attempt(batch: List<PendingWrite>, types: List<BlockTypeDefinition>, customEvents: List<CustomEventDefinition>, overwriting: Set<String>, unregenerated: RegeneratedCode?): BatchResult {
        val unreadable = LinkedHashMap<FailedWrite.Subject, UnreadableDefinitionException>()
        // Before anything is written, since what belongs to a write that can't be made may come before it.
        batch.forEach { write ->
            val path = write.definitionPath ?: return@forEach
            try {
                repository.requireReadable(path)
            } catch (exception: UnreadableDefinitionException) {
                unreadable[checkNotNull(write.subject)] = exception
            } catch (exception: Throwable) {
                if (exception is CancellationException) throw exception
                return BatchResult(writtenCount = 0, failure = BatchFailure(write, exception))
            }
        }
        val refused = LeftOutWrites.subjectsOf(batch, unreadable)
        val leftOut = batch.filter { it.subject in refused }
        batch.forEachIndexed { index, write ->
            if (write.subject in refused) return@forEachIndexed
            try {
                repository.writingAs(write.writers) { make(write) }
            } catch (exception: Throwable) {
                if (exception is CancellationException) throw exception
                return BatchResult(writtenCount = index, failure = BatchFailure(write, exception), refused = refused, leftOut = leftOut)
            }
        }
        if (refused.isNotEmpty()) return BatchResult(writtenCount = batch.size, refused = refused, leftOut = leftOut)
        if (unregenerated != null) return BatchResult(writtenCount = batch.size, regenerated = unregenerated)
        return try {
            val regenerated = repository.writingAs(batch.flatMapTo(HashSet()) { it.writers }) { repository.regenerate(types, overwriting, customEvents) }
            BatchResult(writtenCount = batch.size, regenerated = regenerated, buildFileChanges = syncBuildFiles())
        } catch (exception: Throwable) {
            if (exception is CancellationException) throw exception
            BatchResult(writtenCount = batch.size, failure = BatchFailure(write = null, exception = exception))
        }
    }

    private fun make(write: PendingWrite) = when (write) {
        is PendingWrite.Save -> repository.save(write.definition, write.isReplacing)
        is PendingWrite.Delete -> repository.delete(write.name)
        is PendingWrite.RenameCase -> repository.renameCase(write.kind, write.oldName, write.newName)
        is PendingWrite.SaveProjectBlock -> repository.saveProjectBlock(write.block)
        is PendingWrite.DeleteProjectBlock -> repository.deleteProjectBlock(write.name)
        is PendingWrite.RenameProjectBlockCase -> repository.renameProjectBlockCase(write.oldName, write.newName)
        is PendingWrite.SaveCustomEvent -> repository.saveCustomEvent(write.event)
        is PendingWrite.DeleteCustomEvent -> repository.deleteCustomEvent(write.name)
        is PendingWrite.RenameCustomEventCase -> repository.renameCustomEventCase(write.oldName, write.newName)
        is PendingWrite.CreateFolder -> repository.createFolder(write.kind, write.path)
        is PendingWrite.DeleteFolder -> repository.deleteFolder(write.kind, write.path)
        PendingWrite.Regenerate, is PendingWrite.Overwrite -> Unit
    }

    /**
     * Keeps what the writes [result] left out would have saved, the last of each definition, so that they can be dropped, or
     * makes it a failure whose writes are all to be made again when that can't be kept.
     */
    fun keepLeftOut(result: BatchResult): BatchResult {
        val saves = result.leftOut.filter { it.definitionPath != null }.associateBy { checkNotNull(it.subject) }.values
        return try {
            val keptPaths = repository.keepDropped(saves.associate { checkNotNull(it.definitionPath) to checkNotNull(it.definitionText()) })
            val keptPathsByFile = saves.zip(keptPaths).groupBy({ (write, _) -> result.refused.getValue(checkNotNull(write.subject)).file }, { (_, keptPath) -> keptPath })
            result.copy(dropped = keptPathsByFile.map { (file, paths) -> DroppedChanges(file, paths) })
        } catch (exception: Exception) {
            result.copy(failure = BatchFailure(result.leftOut.first(), exception), refused = emptyMap())
        }
    }
}

/**
 * How a batch of writes went: how many of its writes are dealt with, what failed or the regeneration that followed, and
 * what was left out since a file can't be read.
 *
 * @param refused The subjects left out for good, each with the file it is for.
 * @param leftOut Their writes, to be made again after all when [refused] names none.
 * @param dropped What was kept of them.
 * @param overwritten The changes made outside Kubriko Creator that the writes took the place of.
 */
internal data class BatchResult(
    val writtenCount: Int,
    val failure: BatchFailure? = null,
    val regenerated: RegeneratedCode? = null,
    val buildFileChanges: KubrikoBuildFileChanges? = null,
    val refused: Map<FailedWrite.Subject, UnreadableDefinitionException> = emptyMap(),
    val leftOut: List<PendingWrite> = emptyList(),
    val dropped: List<DroppedChanges> = emptyList(),
    val overwritten: List<OverwrittenDefinition> = emptyList(),
) {

    /**
     * What of [batch] has to be written again after it failed: the writes from the failing one on, those left out that
     * couldn't be kept, and the regeneration the failure skipped.
     */
    fun unwrittenPartOf(batch: List<PendingWrite>) = buildList {
        if (refused.isEmpty()) addAll(leftOut)
        addAll(batch.drop(writtenCount).filter { it !in leftOut })
        if (failure?.write == null) add(PendingWrite.Regenerate)
    }
}

/**
 * The changes dropped because [file] can't be read, and where they are kept, relative to the project root: its own, and those
 * of what a rename to its name would have changed with it.
 */
internal data class DroppedChanges(val file: UnreadableBlockTypeFile, val keptPaths: List<String>)

/**
 * The write of a batch that failed, or a null [write] when the regeneration after it did.
 */
internal class BatchFailure(
    val write: PendingWrite?,
    val exception: Throwable,
)
