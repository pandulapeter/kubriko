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

import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun createMusicPlayer(coroutineScope: CoroutineScope, onProblem: (message: String) -> Unit) = object : MusicPlayer {

    init {
        configureAudioSession()
    }

    override suspend fun preload(uri: String) = withContext(Dispatchers.Default) {
        createPreparedAudioPlayer(uri)?.let(::IosMusicPlayer)
    }

    override suspend fun play(cachedMusic: Any, shouldLoop: Boolean, shouldRestart: Boolean) =
        (cachedMusic as IosMusicPlayer).play(shouldLoop, shouldRestart)

    override fun isPlaying(cachedMusic: Any) = (cachedMusic as IosMusicPlayer).isPlaying

    override fun pause(cachedMusic: Any) = (cachedMusic as IosMusicPlayer).pause()

    override fun stop(cachedMusic: Any) = (cachedMusic as IosMusicPlayer).stop()

    override fun setVolume(cachedMusic: Any, leftVolume: Float, rightVolume: Float) =
        (cachedMusic as IosMusicPlayer).setVolume(leftVolume, rightVolume)

    override fun dispose(cachedMusic: Any) = (cachedMusic as IosMusicPlayer).dispose()

    override fun dispose() = Unit
}

internal actual val musicPauseDelayOnFocusLoss: Long = 0L
