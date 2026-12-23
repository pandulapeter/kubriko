/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.audioPlayback

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.audioPlayback.implementation.AudioCache
import com.pandulapeter.kubriko.audioPlayback.implementation.SoundPlayer
import com.pandulapeter.kubriko.audioPlayback.implementation.createSoundPlayer
import com.pandulapeter.kubriko.logger.Logger
import com.pandulapeter.kubriko.manager.StateManager
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile

internal class SoundManagerImpl(
    private val maximumSimultaneousStreamsOfTheSameSound: Int,
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
    private val initialSoundPlayer: SoundPlayer? = null,
) : SoundManager(isLoggingEnabled, instanceNameForLogging) {
    private val audioCache = AudioCache()

    @Volatile
    private var soundPlayer: SoundPlayer? = null
    private val stateManager by manager<StateManager>()

    override fun onInitialize(kubriko: Kubriko) {
        if (initialSoundPlayer != null) {
            attachSoundPlayer(initialSoundPlayer)
        }
    }

    @Composable
    override fun Composable(windowInsets: WindowInsets) {
        if (soundPlayer == null) {
            attachSoundPlayer(createSoundPlayer(maximumSimultaneousStreamsOfTheSameSound))
        }
    }

    private fun attachSoundPlayer(player: SoundPlayer) {
        soundPlayer = player
        audioCache.attach(
            scope = scope,
            loader = { uri -> load(player, uri) },
            onFailed = { uri ->
                log(
                    message = "Failed to load $uri.",
                    importance = Logger.Importance.HIGH,
                )
            },
            onDiscarded = { sound -> player.dispose(sound) },
        )
    }

    private suspend fun load(player: SoundPlayer, uri: String): Any? {
        log(
            message = "Preloading $uri...",
            importance = Logger.Importance.LOW,
        )
        return player.preload(uri)?.also {
            log(
                message = "${uri.substringAfterLast('/')} preloaded.",
                importance = Logger.Importance.MEDIUM,
            )
        }
    }

    override fun getLoadingProgress(uris: Collection<String>) = audioCache.loadingProgress(uris)

    override fun preload(vararg uris: String) = preload(uris.toSet())

    override fun preload(uris: Collection<String>) = uris.forEach(audioCache::preload)

    override fun play(uri: String, volume: Float) {
        val clampedVolume = playableVolume(volume)
        scope.launch {
            val soundPlayer = soundPlayer
            if (soundPlayer == null) {
                log(
                    message = "Didn't play $uri, because no KubrikoViewport has been shown yet.",
                    importance = Logger.Importance.HIGH,
                )
            } else if (stateManager.isFocused.value) {
                audioCache.get(uri)?.let { sound -> soundPlayer.play(sound, clampedVolume) }
            }
        }
    }

    override fun unload(uri: String) {
        audioCache.remove(uri)?.let { sound -> soundPlayer?.dispose(sound) }
    }

    override fun onDispose() {
        val unloaded = audioCache.detach()
        soundPlayer?.let { soundPlayer ->
            unloaded.forEach { sound -> soundPlayer.dispose(sound) }
            soundPlayer.dispose()
        }
        soundPlayer = null
    }
}

/**
 * [volume] within what every platform's player takes, from 0 to 1: NaN, which no player takes, plays silently.
 */
internal fun playableVolume(volume: Float) = if (volume.isNaN()) 0f else volume.coerceIn(0f, 1f)
