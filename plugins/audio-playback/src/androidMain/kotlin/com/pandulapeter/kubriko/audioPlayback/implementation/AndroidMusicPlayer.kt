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

import android.media.MediaPlayer
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch

/**
 * Plays one track on a prepared [MediaPlayer], which throws when it is used after its release: once disposed, or after
 * a playback error, which no [MediaPlayer] recovers from, every call is ignored.
 */
internal class AndroidMusicPlayer(preparedMediaPlayer: MediaPlayer) {
    private val lock = Any()

    /** Null once released. Only touched while holding [lock]. */
    private var mediaPlayer: MediaPlayer? = preparedMediaPlayer

    val isPlaying get() = withMediaPlayer { it.isPlaying } == true

    init {
        preparedMediaPlayer.setOnErrorListener { _, _, _ ->
            dispose()
            true
        }
    }

    fun play(shouldLoop: Boolean, shouldRestart: Boolean) {
        withMediaPlayer { mediaPlayer ->
            if (shouldRestart) {
                if (mediaPlayer.isPlaying) mediaPlayer.pause()
                mediaPlayer.seekTo(0)
            }
            mediaPlayer.isLooping = shouldLoop
            if (shouldLoop) {
                mediaPlayer.setOnCompletionListener(null)
            } else {
                mediaPlayer.setOnCompletionListener { stop() }
            }
            if (!mediaPlayer.isPlaying) {
                mediaPlayer.start()
            }
        }
    }

    fun pause() {
        // pause() is invalid in the Prepared state and would move a never-started player to Error.
        withMediaPlayer { if (it.isPlaying) it.pause() }
    }

    fun stop() {
        withMediaPlayer {
            if (it.isPlaying) it.pause()
            it.seekTo(0)
        }
    }

    fun setVolume(leftVolume: Float, rightVolume: Float) {
        withMediaPlayer { it.setVolume(leftVolume, rightVolume) }
    }

    /** Releases the player in the background, since that waits for its decoder to shut down. */
    @OptIn(DelicateCoroutinesApi::class)
    fun dispose() {
        val released = synchronized(lock) { mediaPlayer.also { mediaPlayer = null } } ?: return
        GlobalScope.launch(Dispatchers.IO) { released.release() }
    }

    /** The player can fail before its error listener hears of it, in which case it may refuse [action] by throwing. */
    private inline fun <T> withMediaPlayer(action: (MediaPlayer) -> T): T? = synchronized(lock) {
        try {
            mediaPlayer?.let(action)
        } catch (_: IllegalStateException) {
            dispose()
            null
        }
    }
}
