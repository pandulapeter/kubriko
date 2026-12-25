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

import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What [BlockTypesController] keeps beside the types: the project-wide definitions of every [DefinitionKind], whose changes
 * are handed to [queue] to be written, and the hand-written Kotlin the types can use.
 */
internal class ProjectDefinitions(queue: (PendingWrite) -> Unit) {
    private val collections: Map<DefinitionKind<*>, DefinitionCollection<*>> = DefinitionKinds.all.associateWith { DefinitionCollection(it, queue) }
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
     * The type IDs the hand-written classes register for Scenes.
     */
    var handWrittenTypeIds = emptyList<String>()
        private set

    /**
     * The definitions of [kind].
     */
    @Suppress("UNCHECKED_CAST")
    operator fun <T : Any> get(kind: DefinitionKind<T>): DefinitionCollection<T> = collections.getValue(kind) as DefinitionCollection<T>

    /**
     * Every definition, as they are now.
     */
    fun toSets(): DefinitionSets = collections.values.fold(DefinitionSets.EMPTY) { sets, collection -> collection.addedTo(sets) }

    /**
     * The names of the definitions no type may be called.
     */
    val namesSharedWithTypes: List<String> get() = DefinitionKinds.all.filter { it.sharesNamesWithTypes }.flatMap { get(it).names }

    /**
     * The folders the definitions of [kind] are in.
     */
    fun <T : Any> foldersInUse(kind: DefinitionKind<T>): List<String> = get(kind).all.value.map(kind::folderOf)

    /**
     * Takes what [loaded] holds as it is, for the first load.
     */
    fun setLoaded(loaded: LoadedBlockTypes) {
        collections.values.forEach { it.setLoaded(loaded.definitions) }
        setHandWritten(loaded)
    }

    /**
     * Takes what [loaded] holds after a change outside Kubriko Creator.
     */
    fun reload(loaded: LoadedBlockTypes) {
        collections.values.forEach { it.reload(loaded.definitions) }
        setHandWritten(loaded)
    }

    /**
     * Whether [loaded] holds other definitions than these, as [reload] would take them.
     */
    fun differFrom(loaded: LoadedBlockTypes) = collections.values.any { it.differsFrom(loaded.definitions) } || loaded.words != _words.value || loaded.wordHistory != _wordHistory.value || loaded.kotlinParents != _kotlinParents.value || loaded.kotlinManagers != kotlinManagers || loaded.handWrittenTypeIds != handWrittenTypeIds

    private fun setHandWritten(loaded: LoadedBlockTypes) {
        _words.value = loaded.words
        _wordHistory.value = loaded.wordHistory
        _kotlinParents.value = loaded.kotlinParents
        kotlinManagers = loaded.kotlinManagers
        handWrittenTypeIds = loaded.handWrittenTypeIds
    }
}
