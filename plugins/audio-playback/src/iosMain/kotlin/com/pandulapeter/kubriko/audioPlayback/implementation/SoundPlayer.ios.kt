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
        (cachedSound as IosCachedSound).play(volume)
    }

    override fun dispose(cachedSound: Any) = (cachedSound as IosCachedSound).dispose()

    override fun dispose() = Unit
}
