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
import com.pandulapeter.kubriko.audioPlayback.implementation.MusicPlayer
import com.pandulapeter.kubriko.audioPlayback.implementation.createMusicPlayer
import com.pandulapeter.kubriko.audioPlayback.implementation.musicPauseDelayOnFocusLoss
import com.pandulapeter.kubriko.audioPlayback.implementation.onManagerDisposed
import com.pandulapeter.kubriko.logger.Logger
import com.pandulapeter.kubriko.manager.StateManager
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

internal class MusicManagerImpl(
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
    private val initialMusicPlayer: MusicPlayer? = null,
) : MusicManager(isLoggingEnabled, instanceNameForLogging) {
    private val audioCache = AudioCache()
    private var musicPlayer: MusicPlayer? = null
    private val stateManager by manager<StateManager>()
    /** The latest [play] of each URI still waiting for its music to load, for [pause], [stop], and [unload] to call off. */
    private val pendingPlays = MutableStateFlow(persistentMapOf<String, Any>())
    private val volumeConfig = MutableStateFlow(persistentMapOf<String, Pair<Float, Float>>())
    private var defaultVolume: Pair<Float, Float> = Pair(1.0f, 1.0f)

    override fun onInitialize(kubriko: Kubriko) {
        if (initialMusicPlayer != null) {
            attachMusicPlayer(initialMusicPlayer)
        }
    }

    @Composable
    override fun Composable(windowInsets: WindowInsets) {
        if (musicPlayer == null) {
            attachMusicPlayer(createMusicPlayer(scope))
        }
    }

    @OptIn(FlowPreview::class)
    private fun attachMusicPlayer(player: MusicPlayer) {
        musicPlayer = player
        audioCache.attach(
            scope = scope,
            loader = { uri -> load(player, uri) },
            onFailed = { uri ->
                log(
                    message = "Failed to load $uri.",
                    importance = Logger.Importance.HIGH,
                )
            },
            onDiscarded = { music -> player.dispose(music) },
        )
        stateManager.isFocused
            .debounce(musicPauseDelayOnFocusLoss.milliseconds)
            .filterNot { it }
            .onEach { audioCache.uris.forEach(::pauseIfPlaying) }
            .launchIn(scope)
    }

    private suspend fun load(player: MusicPlayer, uri: String): Any? {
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

    override fun getLoadingProgress(uri: String) = getLoadingProgress(setOf(uri))

    override fun getLoadingProgress(uris: Collection<String>) = audioCache.loadingProgress(uris)

    override fun preload(vararg uris: String) = preload(uris.toSet())

    override fun preload(uris: Collection<String>) = uris.forEach(audioCache::preload)

    override fun isPlaying(uri: String) = audioCache.loaded(uri).let { music ->
        music != null && musicPlayer?.isPlaying(music) == true
    }

    override fun play(uri: String, shouldLoop: Boolean, shouldRestart: Boolean) {
        musicPlayer?.let { musicPlayer ->
            if (shouldRestart || !isPlaying(uri)) {
                val request = Any()
                pendingPlays.update { it.putting(uri, request) }
                scope.launch {
                    val music = audioCache.get(uri)
                    if (settlePendingPlay(uri, request) && music != null && stateManager.isFocused.value) {
                        // Apply volume configuration before playing
                        val volume = getVolume(uri)
                        musicPlayer.setVolume(music, volume.first, volume.second)
                        musicPlayer.play(music, shouldLoop, shouldRestart)
                    }
                }
            }
        }
    }

    /** Returns whether [request] is still wanted: neither called off nor followed by another [play] of [uri]. */
    private fun settlePendingPlay(uri: String, request: Any): Boolean {
        while (true) {
            val current = pendingPlays.value
            if (current[uri] !== request) return false
            if (pendingPlays.compareAndSet(current, current.removing(uri))) return true
        }
    }

    private fun callOffPendingPlay(uri: String) = pendingPlays.update { it.removing(uri) }

    override fun pause(uri: String) {
        callOffPendingPlay(uri)
        pauseIfPlaying(uri)
    }

    private fun pauseIfPlaying(uri: String) {
        if (isPlaying(uri)) {
            audioCache.loaded(uri)?.let { music -> musicPlayer?.pause(music) }
        }
    }

    override fun stop(uri: String) {
        callOffPendingPlay(uri)
        audioCache.loaded(uri)?.let { music -> musicPlayer?.let { player -> scope.launch { player.stop(music) } } }
    }

    override fun unload(uri: String) {
        callOffPendingPlay(uri)
        audioCache.remove(uri)?.let { music ->
            musicPlayer?.let { musicPlayer -> scope.launch { musicPlayer.dispose(music) } }
        }
    }

    override fun unloadAll() {
        pendingPlays.value = persistentMapOf()
        val unloaded = audioCache.clear()
        val musicPlayer = musicPlayer ?: return
        scope.launch {
            unloaded.forEach { music -> musicPlayer.dispose(music) }
        }
    }

    override fun setVolume(uri: String, leftVolume: Float, rightVolume: Float) {
        // Store the volume configuration for this URI
        volumeConfig.update { it.putting(uri, Pair(leftVolume, rightVolume)) }

        // If the sound is currently playing, apply volume immediately
        audioCache.loaded(uri)?.let { music ->
            if (isPlaying(uri)) {
                musicPlayer?.setVolume(music, leftVolume, rightVolume)
            }
        }
    }

    override fun setDefaultVolume(leftVolume: Float, rightVolume: Float) {
        defaultVolume = Pair(leftVolume, rightVolume)
    }

    override fun getVolume(uri: String): Pair<Float, Float> = volumeConfig.value[uri] ?: defaultVolume

    override fun onDispose() {
        val unloaded = audioCache.clear()
        musicPlayer?.onManagerDisposed(unloaded)
        musicPlayer = null
    }
}
