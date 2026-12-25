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
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingController
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneEditingState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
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
 * Showing a Scene runs the project's code, which may hang Creator or keep throwing until it closes. So a Scene is kept as
 * [StoredPlace.isOpening] from before its classes are loaded until its view was shown for a while
 * ([SceneEditingController.shownRevision]), and again once Creator gives up on it ([onGivingUp]). One kept like that
 * isn't shown again by itself: it would lock the user out of the project. Closing the project tells that nothing hangs, so
 * then the Scene is kept as any other place.
 *
 * @param isProjectRead Whether everything the center can show was read once.
 * @param exists Whether the page, document, text file, or sprite of a selection is there; [selection] knows of the others.
 */
internal class LastPlace(
    rootDirectory: File,
    private val selection: SelectionController,
    private val sceneEditing: SceneEditingController,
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

    /**
     * What was shown when Creator gave up on it.
     */
    private var givenUpOn: WorkspaceSelection? = null
    private val following = scope.launch {
        isProjectRead.first { it }
        val place = kept.await()?.toSelection()
        if (selection.current.value == WorkspaceSelection.None && place != null && exists(place)) selection.show(place)
        combine(selection.current, sceneEditing.state, sceneEditing.shownRevision, ::placeOf).filterNotNull().distinctUntilChanged().collect(::keep)
    }

    /**
     * Keeps a Scene shown now as one not to open by itself, since what Creator shows keeps throwing, which closes it.
     */
    fun onGivingUp() {
        val shown = selection.current.value
        if (shown !is WorkspaceSelection.Scene) return
        givenUpOn = shown
        keep(shown.toStored(isOpening = true))
    }

    /**
     * Keeps what is shown now and stops following it, since closing the workspace closes the Scene too.
     */
    fun stopFollowing() {
        following.cancel()
        val shown = selection.current.value
        keep(shown.toStored(isOpening = shown == givenUpOn))
    }

    /**
     * Writes the place not written yet, which closing the workspace does before it stops.
     */
    suspend fun flush() {
        saves.closeAndFlush()
    }

    /**
     * What to keep while [shown] is, or null when that is a Scene closed already, which [shown] is about to follow.
     */
    private fun placeOf(shown: WorkspaceSelection, state: SceneEditingState, shownRevision: Int): StoredPlace? = if (shown is WorkspaceSelection.Scene) {
        when (state) {
            SceneEditingState.Closed -> null
            is SceneEditingState.Preparing -> shown.toStored(isOpening = true)
            is SceneEditingState.Open -> shown.toStored(isOpening = state.isUpdating || state.drawnRevision != shownRevision)
            is SceneEditingState.Failed, is SceneEditingState.Unsupported -> shown.toStored()
        }
    } else {
        shown.toStored()
    }

    private fun keep(place: StoredPlace) {
        wasAnythingShown = wasAnythingShown || place.kind != null
        if (wasAnythingShown) saves.save(place)
    }

    companion object {
        const val FILE_NAME = "place.json"
    }
}

/**
 * A [WorkspaceSelection] as it is kept: its [kind], none of them for nothing, and the name or path of what it shows. A kind
 * a newer Kubriko Creator kept is nothing here, and so is a Scene that was still [isOpening] when Creator last ran.
 */
@Serializable
internal data class StoredPlace(
    @SerialName("kind") val kind: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("isOpening") val isOpening: Boolean = false,
) {
    fun toSelection(): WorkspaceSelection? = when (kind) {
        TYPE -> name?.let(WorkspaceSelection::BlockType)
        SCENE -> name?.takeUnless { isOpening }?.let(WorkspaceSelection::Scene)
        PAGE -> name?.let(WorkspaceSelection::Page)
        DOCUMENT -> name?.let(WorkspaceSelection::Document)
        CODE -> name?.let(WorkspaceSelection::Code)
        SPRITE -> name?.let(WorkspaceSelection::Sprite)
        CUSTOM_EVENTS -> WorkspaceSelection.CustomEvents
        CAST -> WorkspaceSelection.Cast
        STORY -> WorkspaceSelection.Story
        GAME_MAP -> WorkspaceSelection.GameMap
        else -> null
    }

    companion object {
        const val TYPE = "type"
        const val SCENE = "scene"
        const val PAGE = "page"
        const val DOCUMENT = "document"
        const val CODE = "code"
        const val SPRITE = "sprite"
        const val CUSTOM_EVENTS = "customEvents"
        const val CAST = "cast"
        const val STORY = "story"
        const val GAME_MAP = "gameMap"
    }
}

/**
 * [this] as it is kept, a Scene that [isOpening] as one.
 */
internal fun WorkspaceSelection.toStored(isOpening: Boolean = false): StoredPlace = when (this) {
    is WorkspaceSelection.BlockType -> StoredPlace(StoredPlace.TYPE, name)
    is WorkspaceSelection.Scene -> StoredPlace(StoredPlace.SCENE, name, isOpening)
    is WorkspaceSelection.Page -> StoredPlace(StoredPlace.PAGE, name)
    is WorkspaceSelection.Document -> StoredPlace(StoredPlace.DOCUMENT, path)
    is WorkspaceSelection.Code -> StoredPlace(StoredPlace.CODE, path)
    is WorkspaceSelection.Sprite -> StoredPlace(StoredPlace.SPRITE, path)
    WorkspaceSelection.CustomEvents -> StoredPlace(StoredPlace.CUSTOM_EVENTS)
    WorkspaceSelection.Cast -> StoredPlace(StoredPlace.CAST)
    WorkspaceSelection.Story -> StoredPlace(StoredPlace.STORY)
    WorkspaceSelection.GameMap -> StoredPlace(StoredPlace.GAME_MAP)
    WorkspaceSelection.None -> StoredPlace()
}
