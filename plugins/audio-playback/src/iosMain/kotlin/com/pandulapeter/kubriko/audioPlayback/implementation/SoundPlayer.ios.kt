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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
internal actual fun createSoundPlayer(
    maximumSimultaneousStreamsOfTheSameSound: Int,
) = object : SoundPlayer {

    init {
        configureAudioSession()
    }

    override suspend fun preload(uri: String) = withContext(Dispatchers.Default) {
        IosCachedSound(List(maximumSimultaneousStreamsOfTheSameSound) { createPreparedAudioPlayer(uri) ?: return@withContext null })
    }

    override suspend fun play(cachedSound: Any, volume: Float) = withContext(Dispatchers.Default) {
        cachedSound as IosCachedSound
        repeat(MAXIMUM_ATTEMPTS) {
            if (cachedSound.playOnIdlePlayer(volume)) return@withContext
            delay(RETRY_DELAY_IN_MILLISECONDS)
        }
        cachedSound.playOnFirstPlayer(volume)
    }

    override fun dispose(cachedSound: Any) = (cachedSound as IosCachedSound).dispose()

    override fun dispose() = Unit
}

private const val MAXIMUM_ATTEMPTS = 10
private const val RETRY_DELAY_IN_MILLISECONDS = 5L
