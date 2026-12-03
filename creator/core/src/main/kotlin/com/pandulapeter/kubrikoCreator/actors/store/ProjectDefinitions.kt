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
     * Makes [blocks] the project custom Blocks, in their order, deleting the files of those gone before writing those
     * changed, so a name changing only its case keeps its file.
     */
    fun putProjectBlocks(blocks: List<EventDefinition>) {
        val kept = blocks.filter { it.type.isCustomBlock && it.name != null }
        val before = _projectBlocks.value
        _projectBlocks.value = kept
        val keptNames = kept.mapTo(HashSet()) { it.name }
        before.mapNotNull { it.name }.filter { it !in keptNames }.forEach { queue(PendingWrite.DeleteProjectBlock(it)) }
        kept.filter { it !in before }.forEach { queue(PendingWrite.SaveProjectBlock(it)) }
    }

    fun deleteProjectBlock(name: String) {
        _projectBlocks.value = _projectBlocks.value.filter { it.name != name }
        queue(PendingWrite.DeleteProjectBlock(name))
    }

    /**
     * Adds [event], or replaces the custom Event of its name, keeping them sorted by name.
     */
    fun putCustomEvent(event: CustomEventDefinition) {
        _customEvents.value = (_customEvents.value.filter { it.name != event.name } + event).sortedBy { it.name }
        queue(PendingWrite.SaveCustomEvent(event))
    }

    fun deleteCustomEvent(name: String) {
        _customEvents.value = _customEvents.value.filter { it.name != name }
        queue(PendingWrite.DeleteCustomEvent(name))
    }
}
