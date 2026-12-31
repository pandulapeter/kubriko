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

/**
 * Plays the tracks that [preload] returns. Everything but [preload] and [play] is called on the thread of the game, so it
 * must not block it, and any call may meet a track that another thread has just disposed, which has to ignore it.
 */
internal interface MusicPlayer {

    suspend fun preload(uri: String): Any?

    suspend fun play(cachedMusic: Any, shouldLoop: Boolean, shouldRestart: Boolean)

    fun isPlaying(cachedMusic: Any): Boolean

    fun pause(cachedMusic: Any)

    fun stop(cachedMusic: Any)

    fun setVolume(cachedMusic: Any, leftVolume: Float, rightVolume: Float)

    fun dispose(cachedMusic: Any)

    fun dispose()
}

/**
 * @param onProblem Told what keeps a loaded track from being heard, where a platform finds out.
 */
@Composable
internal expect fun createMusicPlayer(coroutineScope: CoroutineScope, onProblem: (message: String) -> Unit): MusicPlayer

internal expect val musicPauseDelayOnFocusLoss: Long
