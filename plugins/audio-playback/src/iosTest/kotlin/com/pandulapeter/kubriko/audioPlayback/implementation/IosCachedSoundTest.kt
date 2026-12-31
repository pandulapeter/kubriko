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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IosCachedSoundTest {
    private val uri = silentAudioFile(durationInMilliseconds = 100)
    private val players = List(5) { FakeAudioPlayer(uri) }
    private val sound = IosCachedSound(players)

    @Test
    fun moreSoundsThanPlayersCutOffTheOldestOnes() {
        repeat(5) { sound.play(volume = 1f) }
        players.forEach { it.setCurrentTime(1.0) }

        repeat(2) { sound.play(volume = 0.5f) }

        assertEquals(listOf(0.0, 0.0, 1.0, 1.0, 1.0), players.map { it.currentTime() })
        assertEquals(listOf(0.5f, 0.5f, 1f, 1f, 1f), players.map { it.volume })
        assertTrue(players.all { it.isPlaying() })
    }
}
