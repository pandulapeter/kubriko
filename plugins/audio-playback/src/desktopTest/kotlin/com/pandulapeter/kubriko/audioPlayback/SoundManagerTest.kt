/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.audioPlayback

import com.pandulapeter.kubriko.audioPlayback.implementation.SoundPlayer
import com.pandulapeter.kubriko.audioPlayback.implementation.playableVolume
import com.pandulapeter.kubriko.logger.Logger
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SoundManagerTest {

    private val soundManager = SoundManager.newInstance()
    private val kubriko: ManualKubriko = newManualKubriko(soundManager)

    @AfterTest
    fun tearDown() = kubriko.dispose()

    @Test
    fun nothingLoadsBeforeTheFirstComposition() {
        soundManager.preload(URI)
        soundManager.play(URI)
        kubriko.tick(count = 5)

        assertEquals(0f, runBlocking { soundManager.getLoadingProgress(listOf(URI)).first() })
    }

    @Test
    fun loadingProgressOfNoUrisIsComplete() {
        assertEquals(1f, runBlocking { soundManager.getLoadingProgress(emptyList()).first() })
    }

    @Test
    fun aVolumeIsClampedToWhatEveryPlayerTakes() {
        assertEquals(listOf(0f, 0f, 0.5f, 1f, 0f), listOf(-1f, 0f, 0.5f, 2f, Float.NaN).map(::playableVolume))
    }

    @Test
    fun playingBeforeTheFirstCompositionIsLogged() {
        val soundManager = SoundManager.newInstance(isLoggingEnabled = true, instanceNameForLogging = "playBeforeViewport")
        newManualKubriko(soundManager).use { kubriko ->
            soundManager.play(URI)

            kubriko.tickUntil {
                Logger.logs.value.any { entry ->
                    entry.source == "SoundManager@playBeforeViewport" && entry.importance == Logger.Importance.HIGH && URI in entry.message
                }
            }
        }
    }

    @Test
    fun anUnloadedSoundIsDisposedEvenIfTheGameIsDisposedRightAfter() {
        val soundPlayer = FakeSoundPlayer()
        val soundManager = SoundManagerImpl(
            maximumSimultaneousStreamsOfTheSameSound = 1,
            isLoggingEnabled = false,
            instanceNameForLogging = null,
            initialSoundPlayer = soundPlayer,
        )
        newManualKubriko(soundManager).use { kubriko ->
            soundManager.preload(URI)
            kubriko.tickUntil { runBlocking { soundManager.getLoadingProgress(listOf(URI)).first() } == 1f }

            soundManager.unload(URI)
        }

        assertEquals(listOf<Any>(URI), soundPlayer.disposedSounds.toList())
    }

    /** Loads every sound as its own URI. */
    private class FakeSoundPlayer : SoundPlayer {
        val disposedSounds = ConcurrentLinkedQueue<Any>()

        override suspend fun preload(uri: String): Any = uri

        override suspend fun play(cachedSound: Any, volume: Float) = Unit

        override fun dispose(cachedSound: Any) {
            disposedSounds.add(cachedSound)
        }

        override fun dispose() = Unit
    }

    private companion object {
        const val URI = "files/sounds/click.wav"
    }
}
