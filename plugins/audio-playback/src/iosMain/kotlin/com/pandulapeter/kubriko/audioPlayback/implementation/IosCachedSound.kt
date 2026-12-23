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

import platform.AVFAudio.AVAudioPlayer
import platform.Foundation.NSLock

/**
 * A sound with a pool of [players], so that it can be played several times at once. Once disposed it never starts again.
 */
internal class IosCachedSound(private val players: List<AVAudioPlayer>) {
    private val lock = NSLock()

    /** Only touched while holding [lock]. */
    private var isDisposed = false

    /** Returns false when the sound should be played but no idle player could start it. */
    fun playOnIdlePlayer(volume: Float): Boolean = lock.withLock {
        isDisposed || players.firstOrNull { !it.isPlaying() }?.also { it.setVolume(volume) }?.play() == true
    }

    /** Cuts off the first player to play the sound on it. */
    fun playOnFirstPlayer(volume: Float) = lock.withLock {
        val player = players.firstOrNull()
        if (!isDisposed && player != null) {
            player.stop()
            player.setCurrentTime(0.0)
            player.setVolume(volume)
            player.play()
        }
    }

    fun dispose() = lock.withLock {
        isDisposed = true
        players.forEach {
            if (it.isPlaying()) {
                it.stop()
            }
        }
    }
}
