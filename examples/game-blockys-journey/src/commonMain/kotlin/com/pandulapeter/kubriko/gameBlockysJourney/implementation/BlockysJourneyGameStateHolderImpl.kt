/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gameBlockysJourney.implementation

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.audioPlayback.MusicManager
import com.pandulapeter.kubriko.audioPlayback.SoundManager
import com.pandulapeter.kubriko.gameBlockysJourney.implementation.actors.Block
import com.pandulapeter.kubriko.gameBlockysJourney.implementation.actors.Blocky
import com.pandulapeter.kubriko.gameBlockysJourney.implementation.managers.AudioManager
import com.pandulapeter.kubriko.gameBlockysJourney.implementation.managers.GameplayManager
import com.pandulapeter.kubriko.gameBlockysJourney.implementation.managers.LoadingManager
import com.pandulapeter.kubriko.gameBlockysJourney.implementation.managers.UIManager
import com.pandulapeter.kubriko.gameBlockysJourney.implementation.managers.UserPreferencesManager
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.keyboardInput.KeyboardInputManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.persistence.PersistenceManager
import com.pandulapeter.kubriko.pointerInput.PointerInputManager
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.shaders.ShaderManager
import com.pandulapeter.kubriko.shared.SceneEditorConnection
import com.pandulapeter.kubriko.sprites.SpriteManager
import com.pandulapeter.kubriko.types.SceneSize
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class BlockysJourneyGameStateHolderImpl(
    webRootPathName: String,
    isSceneEditorEnabled: Boolean,
    sceneEditorConnection: SceneEditorConnection?,
    isLoggingEnabled: Boolean,
) : BlockysJourneyGameStateHolder {

    /** The connection to the desktop scene editor window, `null` where the editor button is not shown. */
    val sceneEditorConnection = sceneEditorConnection?.takeIf { isSceneEditorEnabled }

    val backgroundSerializationManager = EditableMetadata.newSerializationManagerInstance(
        EditableMetadata.create<Blocky, Blocky.State>(typeId = "Blocky") {
            Blocky.State(body = BoxBody(initialPosition = it, initialSize = SceneSize(256.sceneUnit, 256.sceneUnit)))
        },
        EditableMetadata.create<Block, Block.State>(typeId = "Block") {
            Block.State(body = BoxBody(initialPosition = it, initialSize = SceneSize(512.sceneUnit, 512.sceneUnit)))
        },
        isLoggingEnabled = isLoggingEnabled,
        instanceNameForLogging = LOG_TAG,
    )
    val customManagersForSceneEditor by lazy {
        listOf(
            sharedSpriteManager,
        )
    }
    private val sharedMusicManager by lazy {
        MusicManager.newInstance(
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = LOG_TAG,
        )
    }
    private val sharedSoundManager by lazy {
        SoundManager.newInstance(
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = LOG_TAG,
        )
    }
    private val sharedSpriteManager by lazy {
        SpriteManager.newInstance(
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = LOG_TAG,
        )
    }
    private val persistenceManager by lazy {
        PersistenceManager.newInstance(
            fileName = "kubrikoBlockysJourney",
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = LOG_TAG,
        )
    }
    private val viewportManager by lazy {
        ViewportManager.newInstance(
            aspectRatioMode = ViewportManager.AspectRatioMode.FitVertical(1440.sceneUnit),
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = LOG_TAG,
        )
    }
    private val shaderManager by lazy {
        ShaderManager.newInstance(
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = LOG_TAG,
        )
    }
    val sharedLoadingManager by lazy {
        LoadingManager(
            webRootPathName = webRootPathName,
        )
    }
    val stateManager by lazy {
        StateManager.newInstance(
            shouldAutoStart = false,
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = LOG_TAG,
        )
    }
    val sharedUserPreferencesManager by lazy {
        UserPreferencesManager(persistenceManager)
    }
    val audioManager by lazy {
        AudioManager(
            stateManager = stateManager,
            userPreferencesManager = sharedUserPreferencesManager,
            webRootPathName = webRootPathName,
        )
    }
    private val keyboardInputManager by lazy {
        KeyboardInputManager.newInstance(
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = LOG_TAG,
        )
    }
    private val pointerInputManager by lazy {
        PointerInputManager.newInstance(
            isActiveAboveViewport = true,
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = LOG_TAG,
        )
    }
    private val gameplayManager by lazy {
        GameplayManager()
    }
    val uiManager by lazy {
        UIManager(
            onBackNavigationRequested = { backNavigationIntent.tryEmit(Unit) },
        )
    }
    val backgroundKubriko by lazy {
        Kubriko.newInstance(
            sharedMusicManager,
            sharedSoundManager,
            sharedSpriteManager,
            sharedLoadingManager,
            backgroundSerializationManager,
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = LOG_TAG_BACKGROUND,
        )
    }
    private val _kubriko by lazy {
        MutableStateFlow(
            Kubriko.newInstance(
                persistenceManager,
                sharedUserPreferencesManager,
                sharedMusicManager,
                sharedSoundManager,
                sharedSpriteManager,
                sharedLoadingManager,
                stateManager,
                shaderManager,
                viewportManager,
                keyboardInputManager,
                pointerInputManager,
                audioManager,
                gameplayManager,
                uiManager,
                isLoggingEnabled = isLoggingEnabled,
                instanceNameForLogging = LOG_TAG,
            )
        )
    }
    override val kubriko by lazy {
        _kubriko.asStateFlow()
    }

    override fun setMusicWanted(isWanted: Boolean) = audioManager.setMusicWanted(isWanted)

    override val backNavigationIntent = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    override fun navigateBack(
        isInFullscreenMode: Boolean,
        onFullscreenModeToggled: () -> Unit,
    ) = sharedLoadingManager.isLoadingDone.also {
        if (it) {
            val action = backNavigationAction(
                isRunning = stateManager.isRunning.value,
                isInfoDialogVisible = uiManager.isInfoDialogVisible.value,
                isInFullscreenMode = isInFullscreenMode,
            )
            when (action) {
                BackNavigationAction.PAUSE -> {
                    audioManager.playButtonToggleSoundEffect()
                    stateManager.updateIsRunning(false)
                }

                BackNavigationAction.CLOSE_INFO_DIALOG -> uiManager.onInfoDialogClosed()
                BackNavigationAction.EXIT_FULLSCREEN -> uiManager.onFullscreenToggled(onFullscreenModeToggled)
                BackNavigationAction.TOGGLE_CLOSE_CONFIRMATION -> uiManager.onCloseConfirmationToggled()
            }
        }
    }

    override fun dispose() {
        backgroundKubriko.dispose()
        kubriko.value.dispose()
    }
}

private const val LOG_TAG = "BJ"
private const val LOG_TAG_BACKGROUND = "$LOG_TAG-Background"
