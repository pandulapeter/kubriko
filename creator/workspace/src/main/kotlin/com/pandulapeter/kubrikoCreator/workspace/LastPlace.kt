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

import com.pandulapeter.kubrikoCreator.project.LocalProjectStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File

/**
 * What the center shows, kept for the project on this computer in `.kubriko/local/place.json`, so that it opens on what was
 * open when it was closed. That is shown once the project is read, unless something is shown by then; where it no longer
 * exists nothing is, and what is kept stays until something else is shown.
 *
 * @param isProjectRead Whether everything the center can show was read once.
 * @param exists Whether the page, document, or sprite of a selection is there; [selection] knows of the others.
 */
internal class LastPlace(
    rootDirectory: File,
    private val selection: SelectionController,
    isProjectRead: StateFlow<Boolean>,
    exists: (WorkspaceSelection) -> Boolean,
    scope: CoroutineScope,
    ioDispatcher: CoroutineDispatcher,
) {
    private val store = LocalProjectStore(rootDirectory, FILE_NAME, StoredPlace.serializer())
    private val kept = CompletableDeferred<StoredPlace?>()
    private var written: StoredPlace? = null
    private val saves = LatestValueSaver<StoredPlace>(
        scope = scope,
        ioDispatcher = ioDispatcher,
        beforeFirstWrite = {
            written = store.read()
            kept.complete(written)
        },
    ) { place ->
        if (place != written && store.write(place)) written = place
    }
    private var wasAnythingShown = false
    private val following = scope.launch {
        isProjectRead.first { it }
        val place = kept.await()?.toSelection()
        if (selection.current.value == WorkspaceSelection.None && place != null && exists(place)) selection.show(place)
        selection.current.collect(::keep)
    }

    /**
     * Keeps what is shown now and stops following it, since closing the workspace closes the Scene too.
     */
    fun stopFollowing() {
        following.cancel()
        keep(selection.current.value)
    }

    /**
     * Writes the place not written yet, which closing the workspace does before it stops.
     */
    suspend fun flush() {
        saves.closeAndFlush()
    }

    private fun keep(shown: WorkspaceSelection) {
        wasAnythingShown = wasAnythingShown || shown != WorkspaceSelection.None
        if (wasAnythingShown) saves.save(shown.toStored())
    }

    companion object {
        const val FILE_NAME = "place.json"
    }
}

/**
 * A [WorkspaceSelection] as it is kept: its [kind], none of them for nothing, and the name or path of what it shows. A kind
 * a newer Kubriko Creator kept is nothing here.
 */
@Serializable
internal data class StoredPlace(
    @SerialName("kind") val kind: String? = null,
    @SerialName("name") val name: String? = null,
) {
    fun toSelection(): WorkspaceSelection? = when (kind) {
        TYPE -> name?.let(WorkspaceSelection::BlockType)
        SCENE -> name?.let(WorkspaceSelection::Scene)
        PAGE -> name?.let(WorkspaceSelection::Page)
        DOCUMENT -> name?.let(WorkspaceSelection::Document)
        SPRITE -> name?.let(WorkspaceSelection::Sprite)
        CUSTOM_EVENTS -> WorkspaceSelection.CustomEvents
        GAME_MAP -> WorkspaceSelection.GameMap
        else -> null
    }

    companion object {
        const val TYPE = "type"
        const val SCENE = "scene"
        const val PAGE = "page"
        const val DOCUMENT = "document"
        const val SPRITE = "sprite"
        const val CUSTOM_EVENTS = "customEvents"
        const val GAME_MAP = "gameMap"
    }
}

/**
 * [this] as it is kept.
 */
internal fun WorkspaceSelection.toStored(): StoredPlace = when (this) {
    is WorkspaceSelection.BlockType -> StoredPlace(StoredPlace.TYPE, name)
    is WorkspaceSelection.Scene -> StoredPlace(StoredPlace.SCENE, name)
    is WorkspaceSelection.Page -> StoredPlace(StoredPlace.PAGE, name)
    is WorkspaceSelection.Document -> StoredPlace(StoredPlace.DOCUMENT, path)
    is WorkspaceSelection.Sprite -> StoredPlace(StoredPlace.SPRITE, path)
    WorkspaceSelection.CustomEvents -> StoredPlace(StoredPlace.CUSTOM_EVENTS)
    WorkspaceSelection.GameMap -> StoredPlace(StoredPlace.GAME_MAP)
    WorkspaceSelection.None -> StoredPlace()
}
