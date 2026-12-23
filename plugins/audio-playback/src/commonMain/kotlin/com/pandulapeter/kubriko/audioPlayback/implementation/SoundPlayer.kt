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

/**
 * Plays the sounds that [preload] returns. Disposing happens on the thread of the game, so it must not block it, and a
 * [play] may meet a sound that another thread has just disposed, which has to ignore it.
 */
internal interface SoundPlayer {

    suspend fun preload(uri: String): Any?

    /**
     * Plays [cachedSound] at [volume], from 0 to 1.
     */
    suspend fun play(cachedSound: Any, volume: Float)

    fun dispose(cachedSound: Any)

    fun dispose()
}

@Composable
internal expect fun createSoundPlayer(maximumSimultaneousStreamsOfTheSameSound: Int): SoundPlayer
