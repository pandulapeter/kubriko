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

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal actual fun createMusicPlayer(coroutineScope: CoroutineScope, onProblem: (message: String) -> Unit) = object : MusicPlayer {
    private val context = LocalContext.current.applicationContext

    private fun Context.getFileDescriptor(uri: String) = assets.openFd(uri.removePrefix("file:///android_asset/"))

    override suspend fun preload(uri: String) = withContextOrRelease(Dispatchers.IO, release = AndroidMusicPlayer::dispose) {
        val mediaPlayer = MediaPlayer()
        try {
            context.getFileDescriptor(uri).use { fileDescriptor ->
                mediaPlayer.setDataSource(
                    fileDescriptor.fileDescriptor,
                    fileDescriptor.startOffset,
                    fileDescriptor.length,
                )
            }
            mediaPlayer.prepare()
            AndroidMusicPlayer(mediaPlayer)
        } catch (_: Exception) {
            mediaPlayer.release()
            null
        }
    }

    override suspend fun play(cachedMusic: Any, shouldLoop: Boolean, shouldRestart: Boolean) = withContext(Dispatchers.Default) {
        (cachedMusic as AndroidMusicPlayer).play(shouldLoop, shouldRestart)
    }

    override fun isPlaying(cachedMusic: Any) = (cachedMusic as AndroidMusicPlayer).isPlaying

    override fun pause(cachedMusic: Any) = (cachedMusic as AndroidMusicPlayer).pause()

    override fun stop(cachedMusic: Any) = (cachedMusic as AndroidMusicPlayer).stop()

    override fun setVolume(cachedMusic: Any, leftVolume: Float, rightVolume: Float) =
        (cachedMusic as AndroidMusicPlayer).setVolume(leftVolume, rightVolume)

    override fun dispose(cachedMusic: Any) = (cachedMusic as AndroidMusicPlayer).dispose()

    override fun dispose() = Unit
}

internal actual val musicPauseDelayOnFocusLoss: Long = 0L
