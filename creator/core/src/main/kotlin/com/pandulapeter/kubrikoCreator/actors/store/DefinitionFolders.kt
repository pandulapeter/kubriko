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

import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.actors.FolderedKind
import com.pandulapeter.kubrikoCreator.actors.withParents
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

/**
 * The folders the definitions of each [FolderedKind] are filed in, those with nothing in them included.
 */
internal class DefinitionFolders {

    /**
     * The folders on disk, with a definition in them or not: as the last load found them and the controller's changes left
     * them since, so that a reload finds them the same.
     */
    private var known = emptyMap<FolderedKind, Set<String>>()

    /**
     * Raised by every load and reload, whose reading of the folders is newer than one [find] began before.
     */
    private var loadCount = 0
    private val _all = MutableStateFlow(emptyMap<FolderedKind, Set<String>>())

    /**
     * Every folder, parents included.
     */
    val all: StateFlow<Map<FolderedKind, Set<String>>> = _all.asStateFlow()

    /**
     * What [read] finds on disk, read again if [find] noted folders meanwhile, which an older reading would take back.
     */
    suspend fun readStored(read: suspend () -> Map<FolderedKind, Set<String>>): Map<FolderedKind, Set<String>> {
        val knownBefore = known
        val stored = read()
        return if (known === knownBefore) stored else readStored(read)
    }

    /**
     * Takes the folders found on disk, which show once [show] is called.
     */
    fun setStored(stored: Map<FolderedKind, Set<String>>) {
        known = stored
        loadCount++
    }

    fun differFrom(stored: Map<FolderedKind, Set<String>>) = (stored != known).also { loadCount++ }

    /**
     * Notes that [path] is or will be on disk, which stays there when what is in it goes, and shows once [show] is called.
     */
    fun add(kind: FolderedKind, path: String) {
        if (path.isNotEmpty()) known = known + (kind to (known[kind].orEmpty() + path).withParents())
    }

    /**
     * Notes the folders of [kind] that [read] finds on disk, which show once [show] is called, but those [foldersToDelete] still
     * has to delete, whether it did before or while they were read. They are read again if a reload took its
     * own reading meanwhile. If they can't be read, nothing is noted.
     */
    suspend fun find(kind: FolderedKind, foldersToDelete: (FolderedKind) -> Set<String>, read: suspend () -> Set<String>) {
        val goingBefore = foldersToDelete(kind)
        val loadCountBefore = loadCount
        val found = try {
            read()
        } catch (_: IOException) {
            return
        }
        if (loadCount != loadCountBefore) return find(kind, foldersToDelete, read)
        val going = goingBefore + foldersToDelete(kind)
        found.filter { path -> going.none { FolderPaths.isWithin(path, it) } }.forEach { add(kind, it) }
    }

    /**
     * Notes that [path] goes, with the folders in it.
     */
    fun remove(kind: FolderedKind, path: String) {
        known = known + (kind to known[kind].orEmpty().filterTo(mutableSetOf()) { !FolderPaths.isWithin(it, path) })
    }

    /**
     * Shows the folders noted, and those in which [foldersInUse] finds definitions.
     */
    fun show(foldersInUse: (FolderedKind) -> Collection<String>) {
        _all.value = FolderedKind.all.associateWith { kind -> (known[kind].orEmpty() + foldersInUse(kind).filter { it.isNotEmpty() }).withParents() }
    }
}
