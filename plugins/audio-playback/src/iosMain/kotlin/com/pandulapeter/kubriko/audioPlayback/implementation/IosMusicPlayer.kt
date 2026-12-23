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

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSLock
import platform.darwin.NSIntegerMax

/**
 * Plays one track, whose calls come from several threads. Once disposed it never starts again.
 */
@OptIn(ExperimentalForeignApi::class)
internal class IosMusicPlayer(private val audioPlayer: AVAudioPlayer) {
    private val lock = NSLock()

    /** Only touched while holding [lock]. */
    private var isDisposed = false

    val isPlaying get() = lock.withLock { audioPlayer.isPlaying() }

    fun play(shouldLoop: Boolean, shouldRestart: Boolean) = lock.withLock {
        if (!isDisposed) {
            audioPlayer.setNumberOfLoops(if (shouldLoop) NSIntegerMax else 0)
            if (shouldRestart) {
                rewind()
            }
            if (!audioPlayer.isPlaying()) {
                audioPlayer.play()
            }
        }
    }

    fun pause() = lock.withLock {
        if (audioPlayer.isPlaying()) {
            audioPlayer.pause()
        }
    }

    fun stop() = lock.withLock { rewind() }

    fun setVolume(leftVolume: Float, rightVolume: Float) = lock.withLock {
        // Overall volume as average of left and right
        audioPlayer.setVolume((leftVolume + rightVolume) / 2f)

        // Pan: -1.0 (left) to 1.0 (right)
        // Calculate pan from the balance between left and right volumes
        val pan = if (leftVolume + rightVolume > 0f) {
            (rightVolume - leftVolume) / (leftVolume + rightVolume)
        } else {
            0f
        }
        audioPlayer.setPan(pan)
    }

    fun dispose() = lock.withLock {
        isDisposed = true
        rewind()
    }

    private fun rewind() {
        if (audioPlayer.isPlaying()) {
            audioPlayer.stop()
        }
        audioPlayer.setCurrentTime(0.0)
    }
}
