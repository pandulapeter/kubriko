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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.EventDefinition

/**
 * A change to the block-built types' files that [BlockTypesController] hasn't written yet. Every batch of them ends with
 * the code regenerated, so [Regenerate] asks for nothing more, and [Overwrite] for that type's hand-made changes to go.
 */
internal sealed interface PendingWrite {

    /**
     * What this write changes on disk by itself, or null for the ones that take effect only in the regeneration.
     */
    val subject: FailedWrite.Subject?

    /**
     * Who queued it ([BlockTypeRepository.currentWriters]), so that its files are attributed to them when it is written.
     */
    val writers: Set<String>

    /**
     * What the renames this write is part of make of what it moves or deletes: the new names, which have to be saved
     * before an old file goes, and without which this isn't made either ([LeftOutWrites]).
     */
    val renamedTo: Set<FailedWrite.Subject> get() = emptySet()

    /**
     * Where the definition this write saves goes, relative to the project root, or null when it saves none.
     */
    val definitionPath: String? get() = null

    /**
     * What it writes there.
     */
    fun definitionText(): String? = null

    /**
     * This write, also queued by [writers].
     */
    fun writtenBy(writers: Set<String>): PendingWrite

    /**
     * Writes [definition], standing for a [Delete] of its name before it too when [isReplacing], which may have been part of
     * a rename ([renamedTo]).
     */
    data class Save(
        val definition: BlockTypeDefinition,
        val isReplacing: Boolean = false,
        override val writers: Set<String> = emptySet(),
        override val renamedTo: Set<FailedWrite.Subject> = emptySet(),
    ) : PendingWrite {
        override val subject get() = FailedWrite.Subject.Type(definition.name)
        override val definitionPath get() = DefinitionPaths.definitionPath(definition)

        override fun definitionText() = DefinitionJson.encode(definition)

        override fun writtenBy(writers: Set<String>) = copy(writers = this.writers + writers)
    }

    /**
     * Deletes the type [name], after those of [newNames] were saved if it was renamed.
     */
    data class Delete(val name: String, override val writers: Set<String> = emptySet(), val newNames: Set<String> = emptySet()) : PendingWrite {
        override val subject get() = FailedWrite.Subject.Type(name)
        override val renamedTo get() = newNames.mapTo(HashSet<FailedWrite.Subject>()) { FailedWrite.Subject.Type(it) }

        override fun writtenBy(writers: Set<String>) = copy(writers = this.writers + writers)
    }

    /**
     * Moves the files of the type [oldName] to [newName], which differs from it only in capital letters, queued before
     * the save of [newName] in place of a [Delete] of [oldName], which on a disk ignoring case would delete what that
     * save wrote.
     */
    data class RenameCase(val kind: BlockTypeKind, val oldName: String, val newName: String, override val writers: Set<String> = emptySet()) : PendingWrite {
        override val subject get() = FailedWrite.Subject.Type(newName)
        override val renamedTo get() = setOf(subject)

        override fun writtenBy(writers: Set<String>) = copy(writers = this.writers + writers)
    }

    data class SaveProjectBlock(val block: EventDefinition, override val writers: Set<String> = emptySet()) : PendingWrite {
        override val subject get() = FailedWrite.Subject.ProjectBlock(checkNotNull(block.name))
        override val definitionPath get() = DefinitionPaths.projectBlockPath(checkNotNull(block.name))

        override fun definitionText() = DefinitionJson.encode(EventDefinition.serializer(), block)

        override fun writtenBy(writers: Set<String>) = copy(writers = this.writers + writers)
    }

    /**
     * Deletes the project custom Block [name], after those of [newNames] were saved if it was renamed.
     */
    data class DeleteProjectBlock(val name: String, override val writers: Set<String> = emptySet(), val newNames: Set<String> = emptySet()) : PendingWrite {
        override val subject get() = FailedWrite.Subject.ProjectBlock(name)
        override val renamedTo get() = newNames.mapTo(HashSet<FailedWrite.Subject>()) { FailedWrite.Subject.ProjectBlock(it) }

        override fun writtenBy(writers: Set<String>) = copy(writers = this.writers + writers)
    }

    /**
     * Moves the file of the project custom Block [oldName] to [newName], as [RenameCase] does a type's.
     */
    data class RenameProjectBlockCase(val oldName: String, val newName: String, override val writers: Set<String> = emptySet()) : PendingWrite {
        override val subject get() = FailedWrite.Subject.ProjectBlock(newName)
        override val renamedTo get() = setOf(subject)

        override fun writtenBy(writers: Set<String>) = copy(writers = this.writers + writers)
    }

    data class SaveCustomEvent(val event: CustomEventDefinition, override val writers: Set<String> = emptySet()) : PendingWrite {
        override val subject get() = FailedWrite.Subject.CustomEvent(event.name)
        override val definitionPath get() = DefinitionPaths.customEventPath(event.name)

        override fun definitionText() = DefinitionJson.encode(CustomEventDefinition.serializer(), event)

        override fun writtenBy(writers: Set<String>) = copy(writers = this.writers + writers)
    }

    /**
     * Deletes the custom Event [name], after those of [newNames] were saved if it was renamed.
     */
    data class DeleteCustomEvent(val name: String, override val writers: Set<String> = emptySet(), val newNames: Set<String> = emptySet()) : PendingWrite {
        override val subject get() = FailedWrite.Subject.CustomEvent(name)
        override val renamedTo get() = newNames.mapTo(HashSet<FailedWrite.Subject>()) { FailedWrite.Subject.CustomEvent(it) }

        override fun writtenBy(writers: Set<String>) = copy(writers = this.writers + writers)
    }

    /**
     * Moves the file of the custom Event [oldName] to [newName], as [RenameCase] does a type's.
     */
    data class RenameCustomEventCase(val oldName: String, val newName: String, override val writers: Set<String> = emptySet()) : PendingWrite {
        override val subject get() = FailedWrite.Subject.CustomEvent(newName)
        override val renamedTo get() = setOf(subject)

        override fun writtenBy(writers: Set<String>) = copy(writers = this.writers + writers)
    }

    data class CreateFolder(val kind: BlockTypeKind, val path: String, override val writers: Set<String> = emptySet()) : PendingWrite {
        override val subject get() = FailedWrite.Subject.Folder(path)

        override fun writtenBy(writers: Set<String>) = copy(writers = this.writers + writers)
    }

    data class DeleteFolder(val kind: BlockTypeKind, val path: String, override val writers: Set<String> = emptySet()) : PendingWrite {
        override val subject get() = FailedWrite.Subject.Folder(path)

        override fun writtenBy(writers: Set<String>) = copy(writers = this.writers + writers)
    }

    data object Regenerate : PendingWrite {
        override val subject = null
        override val writers = emptySet<String>()

        override fun writtenBy(writers: Set<String>) = this
    }

    data class Overwrite(val name: String) : PendingWrite {
        override val subject = null
        override val writers = emptySet<String>()

        override fun writtenBy(writers: Set<String>) = this
    }

    companion object {

        /**
         * [writes] with each type saved once: a save followed by a later save of the same type, with no delete of it in
         * between, keeps its own place with the later definition, and one followed by a later delete of it is dropped. A
         * delete followed by a later save of the same type becomes that save, in the delete's place, replacing what the
         * delete would have removed, so that the type's file is never gone while the save waits. A save never moves after
         * a write that came after it, so a renamed type's old file is still deleted only after the new ones are written, those
         * of a type renamed again included, whose first new name is never saved, and no save or delete of either name merges
         * across a [RenameCase], which moves the files they write. A write standing for several carries the writers of each.
         */
        fun withoutOverwrittenSaves(writes: List<PendingWrite>): List<PendingWrite> {
            val merged = ArrayList<PendingWrite?>(writes.size)
            val openSaveIndices = HashMap<String, Int>()
            val openDeleteIndices = HashMap<String, Int>()
            writes.forEach { write ->
                when (write) {
                    is Save -> {
                        val name = write.definition.name
                        val saveIndex = openSaveIndices[name]
                        val deleteIndex = openDeleteIndices.remove(name)
                        when {
                            saveIndex != null -> merged[saveIndex] = (merged[saveIndex] as Save).let { saved -> write.copy(isReplacing = saved.isReplacing, renamedTo = saved.renamedTo).writtenBy(saved.writers) }
                            deleteIndex != null -> {
                                val deleted = checkNotNull(merged[deleteIndex])
                                merged[deleteIndex] = write.copy(isReplacing = true, renamedTo = deleted.renamedTo).writtenBy(deleted.writers)
                                openSaveIndices[name] = deleteIndex
                            }
                            else -> {
                                openSaveIndices[name] = merged.size
                                merged += write
                            }
                        }
                    }
                    is Delete -> {
                        val dropped = openSaveIndices.remove(write.name)?.let { index -> merged[index].also { merged[index] = null } }
                        val delete = write.writtenBy(dropped?.writers.orEmpty())
                        // Renamed twice, the first name's file goes only once the last name's is written.
                        val renamedToThis = if (write.newNames.isEmpty()) emptyList() else merged.filterIsInstance<Delete>().filter { write.name in it.newNames }
                        renamedToThis.forEach { earlier ->
                            merged[merged.indexOf(earlier)] = null
                            if (earlier.name in openDeleteIndices) openDeleteIndices[earlier.name] = merged.size
                            merged += earlier.copy(newNames = earlier.newNames - write.name + write.newNames)
                        }
                        val deleteIndex = openDeleteIndices[write.name]
                        if (deleteIndex == null) {
                            openDeleteIndices[write.name] = merged.size
                            merged += delete
                        } else {
                            merged[deleteIndex] = checkNotNull(merged[deleteIndex]).writtenBy(delete.writers)
                        }
                    }
                    is RenameCase -> {
                        listOf(write.oldName, write.newName).forEach { name ->
                            openSaveIndices.remove(name)
                            openDeleteIndices.remove(name)
                        }
                        merged += write
                    }
                    else -> merged += write
                }
            }
            return merged.filterNotNull()
        }
    }
}
