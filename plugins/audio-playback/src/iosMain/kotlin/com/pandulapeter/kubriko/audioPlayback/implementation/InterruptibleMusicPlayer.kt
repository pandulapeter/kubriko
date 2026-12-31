/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.audioPlayback.implementation

import kotlinx.coroutines.Dispatchers
import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSLock

/**
 * Plays [IosMusicPlayer]s, and starts the ones that the system interrupted again when it lets the app play.
 */
internal class InterruptibleMusicPlayer(
    private val createAudioPlayer: (uri: String) -> AVAudioPlayer? = ::createPreparedAudioPlayer,
) : MusicPlayer {
    private val lock = NSLock()

    /** Every track that is not disposed. Only touched while holding [lock]. */
    private val tracks = mutableListOf<IosMusicPlayer>()

    private val interruptions = AudioInterruptions(
        onBegan = { currentTracks().forEach(IosMusicPlayer::onInterruptionBegan) },
        onEnded = {
            configureAudioSession()
            currentTracks().forEach(IosMusicPlayer::onInterruptionEnded)
        },
    )

    init {
        configureAudioSession()
    }

    private fun currentTracks() = lock.withLock { tracks.toList() }

    override suspend fun preload(uri: String) = withContextOrRelease(Dispatchers.Default, release = { track: IosMusicPlayer -> dispose(track) }) {
        createAudioPlayer(uri)
            ?.let { IosMusicPlayer(it, isSessionInterrupted = interruptions::isInterrupted) }
            ?.also { track -> lock.withLock { tracks.add(track) } }
    }

    override suspend fun play(cachedMusic: Any, shouldLoop: Boolean, shouldRestart: Boolean) =
        (cachedMusic as IosMusicPlayer).play(shouldLoop, shouldRestart)

    override fun isPlaying(cachedMusic: Any) = (cachedMusic as IosMusicPlayer).isPlaying

    override fun pause(cachedMusic: Any) = (cachedMusic as IosMusicPlayer).pause()

    override fun stop(cachedMusic: Any) = (cachedMusic as IosMusicPlayer).stop()

    override fun setVolume(cachedMusic: Any, leftVolume: Float, rightVolume: Float) =
        (cachedMusic as IosMusicPlayer).setVolume(leftVolume, rightVolume)

    override fun dispose(cachedMusic: Any) {
        lock.withLock { tracks.remove(cachedMusic) }
        (cachedMusic as IosMusicPlayer).dispose()
    }

    override fun dispose() = interruptions.dispose()
}
