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
import com.pandulapeter.kubriko.audioPlayback.implementation.playableVolume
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.milliseconds

internal class MusicManagerImpl(
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
    private val initialMusicPlayer: MusicPlayer? = null,
) : MusicManager(isLoggingEnabled, instanceNameForLogging) {
    private val audioCache = AudioCache()

    @Volatile
    private var musicPlayer: MusicPlayer? = null

    @Volatile
    private var isDisposed = false
    private val stateManager by manager<StateManager>()

    /** What was last asked of each URI, which a [play] that has to wait checks both before and after it starts. */
    private val lastCommands = MutableStateFlow(persistentMapOf<String, Command>())

    /** Keeps an outdated [play] from overlapping the one that replaced it. */
    private val startMutex = Mutex()
    private val volumeConfig = MutableStateFlow(persistentMapOf<String, Pair<Float, Float>>())

    @Volatile
    private var defaultVolume: Pair<Float, Float> = Pair(1.0f, 1.0f)

    override fun onInitialize(kubriko: Kubriko) {
        if (initialMusicPlayer != null) {
            attachMusicPlayer(initialMusicPlayer)
        }
    }

    @Composable
    override fun Composable(windowInsets: WindowInsets) {
        if (musicPlayer == null) {
            attachMusicPlayer(createMusicPlayer(scope, onProblem = { message -> log(message, importance = Logger.Importance.HIGH) }))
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
            .onEach { audioCache.uris.forEach(::pauseIfLoaded) }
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
        val musicPlayer = musicPlayer
        if (musicPlayer == null) {
            if (!isDisposed) {
                log(
                    message = "Didn't play $uri, because no KubrikoViewport has been shown yet.",
                    importance = Logger.Importance.HIGH,
                )
            }
            return
        }
        // A track that was paused or stopped while it was starting can still report that it plays for a moment.
        if (!shouldRestart && isPlaying(uri) && lastCommands.value[uri] is Command.Play) return
        val command = Command.Play(shouldLoop, shouldRestart)
        issue(uri, command)
        scope.launch {
            val music = audioCache.get(uri) ?: return@launch
            startMutex.withLock { start(musicPlayer, uri, music, command) }
        }
    }

    private suspend fun start(musicPlayer: MusicPlayer, uri: String, music: Any, command: Command.Play) {
        if (lastCommands.value[uri] !== command || !stateManager.isFocused.value) return
        applyVolume(musicPlayer, uri, music)
        musicPlayer.play(music, command.shouldLoop, command.shouldRestart)
        // Whatever arrived during the start found nothing playing yet, so it is carried out here.
        when (lastCommands.value[uri]) {
            Command.Pause -> musicPlayer.pause(music)
            Command.Stop -> musicPlayer.stop(music)
            else -> if (!stateManager.isFocused.value) musicPlayer.pause(music)
        }
    }

    /** Sets the volume of [uri] again if it changes in the meantime, so that the latest one always wins. */
    private fun applyVolume(musicPlayer: MusicPlayer, uri: String, music: Any) {
        do {
            val volume = getVolume(uri)
            musicPlayer.setPlayableVolume(music, volume.first, volume.second)
        } while (getVolume(uri) != volume)
    }

    private fun MusicPlayer.setPlayableVolume(music: Any, leftVolume: Float, rightVolume: Float) =
        setVolume(music, playableVolume(leftVolume), playableVolume(rightVolume))

    private fun issue(uri: String, command: Command) = lastCommands.update { it.putting(uri, command) }

    override fun pause(uri: String) {
        issue(uri, Command.Pause)
        pauseIfLoaded(uri)
    }

    /** Also reaches a track that doesn't play right now, which on iOS may be about to come back after an interruption. */
    private fun pauseIfLoaded(uri: String) {
        audioCache.loaded(uri)?.let { music -> musicPlayer?.pause(music) }
    }

    override fun stop(uri: String) {
        issue(uri, Command.Stop)
        audioCache.loaded(uri)?.let { music -> musicPlayer?.stop(music) }
    }

    override fun unload(uri: String) {
        lastCommands.update { it.removing(uri) }
        audioCache.remove(uri)?.let { music -> musicPlayer?.dispose(music) }
    }

    override fun unloadAll() {
        lastCommands.value = persistentMapOf()
        audioCache.clear().forEach { music -> musicPlayer?.dispose(music) }
    }

    override fun setVolume(uri: String, leftVolume: Float, rightVolume: Float) {
        volumeConfig.update { it.putting(uri, Pair(leftVolume, rightVolume)) }
        audioCache.loaded(uri)?.let { music -> musicPlayer?.setPlayableVolume(music, leftVolume, rightVolume) }
    }

    override fun setDefaultVolume(leftVolume: Float, rightVolume: Float) {
        defaultVolume = Pair(leftVolume, rightVolume)
    }

    override fun getVolume(uri: String): Pair<Float, Float> = volumeConfig.value[uri] ?: defaultVolume

    override fun onDispose() {
        isDisposed = true
        val unloaded = audioCache.detach()
        musicPlayer?.onManagerDisposed(unloaded)
        musicPlayer = null
    }

    private sealed interface Command {
        class Play(val shouldLoop: Boolean, val shouldRestart: Boolean) : Command
        data object Pause : Command
        data object Stop : Command
    }
}
