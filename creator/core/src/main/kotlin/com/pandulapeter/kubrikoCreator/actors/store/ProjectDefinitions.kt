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

import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The project-wide definitions [BlockTypesController] keeps beside the types, each in a file of its own: the project's
 * custom Blocks and its custom Events, changed in memory at once and handed to [queue] to be written.
 */
internal class ProjectDefinitions(private val queue: (PendingWrite) -> Unit) {
    private val _projectBlocks = MutableStateFlow(emptyList<EventDefinition>())
    val projectBlocks: StateFlow<List<EventDefinition>> = _projectBlocks.asStateFlow()
    private val _customEvents = MutableStateFlow(emptyList<CustomEventDefinition>())
    val customEvents: StateFlow<List<CustomEventDefinition>> = _customEvents.asStateFlow()
    private val _words = MutableStateFlow(emptyList<KotlinWord>())

    /**
     * The hand-written functions the Blocks can call, which are only ever read.
     */
    val words: StateFlow<List<KotlinWord>> = _words.asStateFlow()

    private val _wordHistory = MutableStateFlow(KotlinWordHistory())

    /**
     * What [words] were before.
     */
    val wordHistory: StateFlow<KotlinWordHistory> = _wordHistory.asStateFlow()

    private val _kotlinParents = MutableStateFlow(emptyList<KotlinParent>())

    /**
     * The hand-written classes the Actor types can extend, which are only ever read.
     */
    val kotlinParents: StateFlow<List<KotlinParent>> = _kotlinParents.asStateFlow()

    /**
     * The hand-written Managers the generated code creates, kept to notice that the game does it itself now, or no longer.
     */
    private var kotlinManagers = emptyList<String>()

    /**
     * Takes what [loaded] holds as it is, for the first load.
     */
    fun setLoaded(loaded: LoadedBlockTypes) {
        _projectBlocks.value = loaded.projectBlocks
        _customEvents.value = loaded.customEvents
        _words.value = loaded.words
        _wordHistory.value = loaded.wordHistory
        _kotlinParents.value = loaded.kotlinParents
        kotlinManagers = loaded.kotlinManagers
    }

    /**
     * Takes what [loaded] holds after a change outside Kubriko Creator, keeping the project custom Blocks shown in their
     * order ([inOrderOfThoseShown]); whether that changed anything.
     */
    fun reload(loaded: LoadedBlockTypes): Boolean {
        val projectBlocks = inOrderOfThoseShown(loaded.projectBlocks)
        if (projectBlocks == _projectBlocks.value && loaded.customEvents == _customEvents.value && loaded.words == _words.value && loaded.wordHistory == _wordHistory.value && loaded.kotlinParents == _kotlinParents.value && loaded.kotlinManagers == kotlinManagers) return false
        _projectBlocks.value = projectBlocks
        _customEvents.value = loaded.customEvents
        _words.value = loaded.words
        _wordHistory.value = loaded.wordHistory
        _kotlinParents.value = loaded.kotlinParents
        kotlinManagers = loaded.kotlinManagers
        return true
    }

    /**
     * Whether [loaded] holds other definitions than these, as [reload] would take them.
     */
    fun differFrom(loaded: LoadedBlockTypes) = inOrderOfThoseShown(loaded.projectBlocks) != _projectBlocks.value || loaded.customEvents != _customEvents.value || loaded.words != _words.value || loaded.wordHistory != _wordHistory.value || loaded.kotlinParents != _kotlinParents.value || loaded.kotlinManagers != kotlinManagers

    fun putProjectBlock(block: EventDefinition) {
        val name = checkNotNull(block.name)
        val blocks = _projectBlocks.value
        val index = blocks.indexOfFirst { it.name == name }
        putProjectBlocks(if (index < 0) blocks + block else blocks.toMutableList().also { it[index] = block })
    }

    /**
     * [loaded] in the order of the project custom Blocks shown now, those new to it after them, as loaded: Event indices
     * address them, in the editor and in the undo history, so a reload doesn't move those that stayed.
     */
    private fun inOrderOfThoseShown(loaded: List<EventDefinition>): List<EventDefinition> {
        val byName = loaded.associateBy { it.name }
        val shown = _projectBlocks.value.mapNotNull { byName[it.name] }
        val shownNames = shown.mapTo(HashSet()) { it.name }
        return shown + loaded.filter { it.name !in shownNames }
    }

    /**
     * Makes [blocks] the project custom Blocks, in their order.
     */
    fun putProjectBlocks(blocks: List<EventDefinition>) {
        val kept = blocks.filter { it.type.isCustomBlock && it.name != null }
        val before = _projectBlocks.value
        _projectBlocks.value = kept
        val keptNames = kept.mapTo(HashSet()) { it.name }
        queueReplacing(
            deleted = before.mapNotNull { it.name }.filter { it !in keptNames },
            saves = kept.filter { it !in before }.associate { checkNotNull(it.name) to PendingWrite.SaveDefinition(DefinitionKinds.PROJECT_BLOCKS, it) },
            renameCase = { oldName, newName -> PendingWrite.RenameDefinitionCase(DefinitionKinds.PROJECT_BLOCKS, oldName, newName) },
            delete = { name, newNames -> PendingWrite.DeleteDefinition(DefinitionKinds.PROJECT_BLOCKS, name, newNames = newNames) },
        )
    }

    /**
     * Queues [saves], by the names they concern, and then a [delete] of each of the [deleted] names, so that a renamed
     * definition's old file goes only once the new ones are written, whichever of them it became. One whose name changed only in
     * capital letters has its file moved first instead ([renameCase]), since a disk ignoring them would delete what the save
     * wrote.
     */
    private fun queueReplacing(
        deleted: List<String>,
        saves: Map<String, PendingWrite>,
        renameCase: (oldName: String, newName: String) -> PendingWrite,
        delete: (name: String, newNames: Set<String>) -> PendingWrite,
    ) {
        val newCases = deleted.associateWith { name -> saves.keys.firstOrNull { it.equals(name, ignoreCase = true) } }
        newCases.forEach { (name, newCase) -> if (newCase != null) queue(renameCase(name, newCase)) }
        saves.values.forEach(queue)
        newCases.forEach { (name, newCase) -> if (newCase == null) queue(delete(name, saves.keys)) }
    }

    fun deleteProjectBlock(name: String) {
        _projectBlocks.value = _projectBlocks.value.filter { it.name != name }
        queue(PendingWrite.DeleteDefinition(DefinitionKinds.PROJECT_BLOCKS, name))
    }

    /**
     * Deletes the custom Events named in [delete], and adds [put], each replacing the one of its name, keeping them sorted by
     * name.
     */
    fun replaceCustomEvents(put: List<CustomEventDefinition>, delete: List<String>) {
        val replaced = put.mapTo(HashSet()) { it.name } + delete
        _customEvents.value = (_customEvents.value.filter { it.name !in replaced } + put).sortedBy { it.name }
        queueReplacing(
            deleted = delete,
            saves = put.associate { it.name to PendingWrite.SaveDefinition(DefinitionKinds.CUSTOM_EVENTS, it) },
            renameCase = { oldName, newName -> PendingWrite.RenameDefinitionCase(DefinitionKinds.CUSTOM_EVENTS, oldName, newName) },
            delete = { name, newNames -> PendingWrite.DeleteDefinition(DefinitionKinds.CUSTOM_EVENTS, name, newNames = newNames) },
        )
    }
}
