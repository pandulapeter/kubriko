/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.commands.folders.FolderMoves
import com.pandulapeter.kubrikoCreator.project.LocalProjectStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File

/**
 * Which of the sidebar's modules, groups, and folders the user opened or closed, by the sidebar's own keys, kept for the
 * project on this computer in `.kubriko/local/sidebar.json`, so the sidebar opens as it was left. A list that shows folders
 * the sidebar doesn't keeps its own in a file of its own, since each forgets what it no longer shows. What is kept is read as
 * soon as the project opens, and what is saved meanwhile is written only after that, so it never replaces what wasn't read yet.
 *
 * @param folderMoves The folders commands move, which what is open inside them follows.
 * @param isProjectRead Whether everything the sidebar shows was read once, so a folder it doesn't show is gone.
 * @param fileName The name of the file in `.kubriko/local/`.
 */
public class SidebarFolderExpansion internal constructor(
    rootDirectory: File,
    scope: CoroutineScope,
    ioDispatcher: CoroutineDispatcher,
    public val folderMoves: FolderMoves = FolderMoves(),
    public val isProjectRead: StateFlow<Boolean> = MutableStateFlow(true),
    fileName: String = FILE_NAME,
) {
    private val store = LocalProjectStore(rootDirectory, fileName, LocalSidebarExpansion.serializer())
    private val _saved = MutableStateFlow<Map<String, Boolean>?>(null)
    private var written = emptyMap<String, Boolean>()
    private val saves = LatestValueSaver<Map<String, Boolean>>(
        scope = scope,
        ioDispatcher = ioDispatcher,
        beforeFirstWrite = {
            written = store.read()?.choices.orEmpty()
            _saved.value = written
        },
    ) { choices ->
        if (choices != written && store.write(LocalSidebarExpansion(choices))) written = choices
    }

    /**
     * The choices as they were left (empty when there are none, or when the file can't be read), or null until those of
     * earlier sessions are read.
     */
    public val saved: StateFlow<Map<String, Boolean>?> = _saved.asStateFlow()

    /**
     * Keeps [choices] in place of what was kept before.
     */
    public fun save(choices: Map<String, Boolean>) {
        if (_saved.value != null) _saved.value = choices
        saves.save(choices)
    }

    /**
     * Writes the choice not written yet, which closing the workspace does before it stops.
     */
    internal suspend fun flush() {
        saves.closeAndFlush()
    }

    internal companion object {
        const val FILE_NAME = "sidebar.json"
        const val CUSTOM_EVENTS_FILE_NAME = "custom-events.json"
    }
}

/**
 * The sidebar's open and closed modules, groups, and folders, by the sidebar's keys, kept in `.kubriko/local/`.
 */
@Serializable
private data class LocalSidebarExpansion(
    @SerialName("choices") val choices: Map<String, Boolean> = emptyMap(),
)
