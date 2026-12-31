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
 *
 * @param isSessionInterrupted Whether the system keeps the app from playing for now.
 */
@OptIn(ExperimentalForeignApi::class)
internal class IosMusicPlayer(
    private val audioPlayer: AVAudioPlayer,
    private val isSessionInterrupted: () -> Boolean,
) {
    private val lock = NSLock()

    /** Only touched while holding [lock]. */
    private var isDisposed = false

    /** Whether the game last asked for the track to play. Only touched while holding [lock]. */
    private var shouldPlay = false

    /** Whether the track is silent only until the interruption ends. Only touched while holding [lock]. */
    private var isInterrupted = false

    /** An interrupted track counts as playing, so that a pause or a loss of the focus reaches it. */
    val isPlaying get() = lock.withLock { audioPlayer.isPlaying() || isInterrupted }

    fun play(shouldLoop: Boolean, shouldRestart: Boolean) = lock.withLock {
        if (!isDisposed) {
            audioPlayer.setNumberOfLoops(if (shouldLoop) NSIntegerMax else 0)
            if (shouldRestart) {
                rewind()
            }
            shouldPlay = true
            if (!audioPlayer.isPlaying()) {
                isInterrupted = !audioPlayer.play() && isSessionInterrupted()
            }
        }
    }

    /** The system has paused the track by now if it was playing. One that has played to its end is back at its start. */
    fun onInterruptionBegan() = lock.withLock {
        isInterrupted = isInterrupted || (shouldPlay && (audioPlayer.isPlaying() || audioPlayer.currentTime > 0.0))
    }

    fun onInterruptionEnded() = lock.withLock {
        if (isInterrupted) {
            isInterrupted = false
            if (!audioPlayer.isPlaying()) {
                audioPlayer.play()
            }
        }
    }

    fun pause() = lock.withLock {
        forgetPlaying()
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

    private fun forgetPlaying() {
        shouldPlay = false
        isInterrupted = false
    }

    private fun rewind() {
        forgetPlaying()
        if (audioPlayer.isPlaying()) {
            audioPlayer.stop()
        }
        audioPlayer.setCurrentTime(0.0)
    }
}
