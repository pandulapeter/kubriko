/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.settings

import androidx.compose.ui.unit.Dp
import com.pandulapeter.kubrikoCreator.ui.components.PanelWidths.Panel
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/**
 * Creator settings ([CreatorSettings]) as they are now, saved after every change. Each save changes only what was
 * changed here, so another Kubriko Creator's changes to other settings are kept; what it changed is read only at start.
 */
internal class CreatorSettingsController(
    private val store: CreatorSettingsStore,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
) {
    private val _settings = MutableStateFlow(store.load())
    val settings = _settings.asStateFlow()
    private val _isAiEnabled = MutableStateFlow(_settings.value.isAiEnabled)

    /**
     * The one check every AI feature reads: the AI panel, the AI's activity and highlights, the MCP server, and the
     * assistant's agents.
     */
    val isAiEnabled: StateFlow<Boolean> = _isAiEnabled.asStateFlow()
    private val saves = Mutex()
    private var lastSave: Job? = null
    private val unsavedChanges = ArrayList<(CreatorSettings) -> CreatorSettings>()

    fun setAiEnabled(isEnabled: Boolean) = update { it.copy(isAiEnabled = isEnabled) }

    fun setFollowingAi(isFollowing: Boolean) = update { it.copy(isFollowingAi = isFollowing) }

    fun setAiFollowDelay(delayInMillis: Int) = update { it.copy(aiFollowDelayInMillis = CreatorSettingsStore.closestAiFollowDelay(delayInMillis)) }

    fun setTurnReviewShown(isShown: Boolean) = update { it.copy(isTurnReviewShown = isShown) }

    fun setConversationProjectsKept(limit: Int) = update { it.copy(conversationProjectsKept = CreatorSettingsStore.closestConversationProjectLimit(limit)) }

    fun setSceneGridSize(size: Int) = update { it.copy(sceneGridSize = CreatorSettingsStore.closestSceneGridSize(size)) }

    fun setSnappingToGrid(isSnapping: Boolean) = update { it.copy(isSnappingToGrid = isSnapping) }

    fun setShowingSceneEdges(isShowing: Boolean) = update { it.copy(isShowingSceneEdges = isShowing) }

    fun setShowingStates(isShowing: Boolean) = update { it.copy(isShowingStates = isShowing) }

    fun setShowingTypesAsPages(isShowing: Boolean) = update { it.copy(isShowingTypesAsPages = isShowing) }

    fun setTheme(theme: ThemeChoice) = update { it.copy(theme = theme) }

    fun setInterfaceScale(scale: Float) = update { it.copy(interfaceScale = CreatorSettingsStore.closestInterfaceScale(scale)) }

    /**
     * Creates new projects in [folder] by default, or in the home folder when it is null.
     */
    fun setDefaultProjectFolder(folder: File?) = update { it.copy(defaultProjectFolder = folder?.absolutePath) }

    fun setPanelSize(panel: Panel, size: Dp) = update { it.copy(panelWidths = it.panelWidths + (panel.id to size.value)) }

    /**
     * Gives [panel] its default size again.
     */
    fun resetPanelSize(panel: Panel) = update { it.copy(panelWidths = it.panelWidths - panel.id) }

    fun setWindow(window: SavedWindow) = update { it.copy(window = window) }

    /**
     * Waits until the last change is saved, which quitting does so that a setting changed just before it is kept. The
     * first save to run writes every change made by then, so once the last one started is done, every change is saved but
     * those of a save that failed, which are tried once more.
     */
    suspend fun awaitSaves() {
        lastSave?.join()
        if (synchronized(unsavedChanges) { unsavedChanges.isNotEmpty() }) save().join()
    }

    private fun update(change: (CreatorSettings) -> CreatorSettings) {
        val settings = change(_settings.value).takeIf { it != _settings.value } ?: return
        _settings.value = settings
        _isAiEnabled.value = settings.isAiEnabled
        synchronized(unsavedChanges) { unsavedChanges += change }
        lastSave = save()
    }

    private fun save(): Job {
        // Saves can start in any order, so the first to run writes every change made by then, in the order made, to what
        // the file holds: another Kubriko Creator may have saved other settings since this one read them. Those that can't be
        // written now go with the next change.
        return scope.launch(ioDispatcher) {
            saves.withLock {
                val changes = synchronized(unsavedChanges) { unsavedChanges.toList().also { unsavedChanges.clear() } }
                if (changes.isNotEmpty() && !store.save(changes, fallback = _settings.value)) {
                    synchronized(unsavedChanges) { unsavedChanges.addAll(0, changes) }
                }
            }
        }
    }
}
