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

import com.pandulapeter.kubriko.audioPlayback.implementation.MusicPlayer
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MusicManagerPlaybackTest {

    private val musicPlayer = FakeMusicPlayer()
    private val musicManager = MusicManagerImpl(
        isLoggingEnabled = false,
        instanceNameForLogging = null,
        initialMusicPlayer = musicPlayer,
    )
    private val kubriko: ManualKubriko = newManualKubriko(musicManager)

    @AfterTest
    fun tearDown() = kubriko.dispose()

    @Test
    fun stopRewindsAPausedTrack() {
        musicManager.play(URI)
        kubriko.tickUntil { musicManager.isPlaying(URI) }
        musicManager.pause(URI)

        musicManager.stop(URI)

        kubriko.tickUntil { musicPlayer.stopCount(URI) == 1 }
    }

    @Test
    fun stopReachesALoadedTrackThatNeverPlayed() {
        musicManager.preload(URI)
        kubriko.tickUntil { runBlocking { musicManager.getLoadingProgress(URI).first() } == 1f }

        musicManager.stop(URI)

        kubriko.tickUntil { musicPlayer.stopCount(URI) == 1 }
    }

    /** On iOS it may be a track that comes back once an interruption is over. */
    @Test
    fun aPauseAndALossOfTheFocusReachATrackThatDoesNotPlay() {
        musicManager.preload(URI)
        kubriko.tickUntil { runBlocking { musicManager.getLoadingProgress(URI).first() } == 1f }

        musicManager.pause(URI)
        kubriko.tickUntil { musicPlayer.pauseCount(URI) == 1 }
        kubriko.setFocused(false)
        kubriko.tickUntil { musicPlayer.pauseCount(URI) == 2 }
    }

    @Test
    fun stopOfAnUnloadedTrackDoesNothing() {
        musicManager.stop(OTHER_URI)
        kubriko.tick(count = 5)

        assertEquals(0, musicPlayer.stopCount(OTHER_URI))
        assertTrue(musicPlayer.preloadedUris.isEmpty())
    }

    private fun assertStaysSilentWhenLoadedAfter(cancelPlayback: () -> Unit) {
        val gate = CompletableDeferred<Unit>()
        musicPlayer.loadGate = gate
        musicManager.play(URI)
        kubriko.tickUntil { URI in musicPlayer.preloadedUris }

        cancelPlayback()
        gate.complete(Unit)
        musicPlayer.loadGate = null
        musicManager.play(OTHER_URI)
        kubriko.tickUntil { musicManager.isPlaying(OTHER_URI) }
        kubriko.tick(count = 5)

        assertEquals(0, musicPlayer.playCount(URI))
    }

    @Test
    fun pausingATrackThatIsStillLoadingKeepsItFromStarting() = assertStaysSilentWhenLoadedAfter { musicManager.pause(URI) }

    @Test
    fun stoppingATrackThatIsStillLoadingKeepsItFromStarting() = assertStaysSilentWhenLoadedAfter { musicManager.stop(URI) }

    @Test
    fun unloadingATrackThatIsStillLoadingKeepsItFromStarting() = assertStaysSilentWhenLoadedAfter { musicManager.unload(URI) }

    @Test
    fun playingATrackAgainAfterItWasPausedWhileLoadingStartsItOnce() {
        val gate = CompletableDeferred<Unit>()
        musicPlayer.loadGate = gate
        musicManager.play(URI)
        kubriko.tickUntil { URI in musicPlayer.preloadedUris }

        musicManager.pause(URI)
        musicManager.play(URI)
        gate.complete(Unit)
        kubriko.tickUntil { musicManager.isPlaying(URI) }
        kubriko.tick(count = 5)

        assertEquals(1, musicPlayer.playCount(URI))
    }

    @Test
    fun playingATrackRightAfterItWasStoppedStartsItAgain() {
        musicManager.play(URI)
        kubriko.tickUntil { musicPlayer.playCount(URI) == 1 }

        musicManager.stop(URI)
        musicManager.play(URI)

        kubriko.tickUntil { musicPlayer.playCount(URI) == 2 && musicManager.isPlaying(URI) }
    }

    @Test
    fun pausingATrackWhileItStartsPausesIt() {
        musicPlayer.beforeStart = { musicManager.pause(URI) }

        musicManager.play(URI)

        kubriko.tickUntil { musicPlayer.playCount(URI) == 1 && !musicManager.isPlaying(URI) }
    }

    @Test
    fun stoppingATrackWhileItStartsStopsAndRewindsIt() {
        musicPlayer.beforeStart = { musicManager.stop(URI) }

        musicManager.play(URI)

        kubriko.tickUntil { musicPlayer.playCount(URI) == 1 && !musicManager.isPlaying(URI) }
        assertTrue(musicPlayer.isAtStart(URI))
    }

    @Test
    fun playingATrackAgainWhileItsPausedStartIsStillGoingOnKeepsItPlaying() {
        musicPlayer.beforeStart = { musicManager.pause(URI) }
        musicPlayer.afterStart = { musicManager.play(URI) }

        musicManager.play(URI)

        kubriko.tickUntil { musicPlayer.playCount(URI) == 2 }
        kubriko.tick(count = 5)
        assertTrue(musicManager.isPlaying(URI))
    }

    @Test
    fun aVolumeSetWhileATrackStartsAppliesToThatPlayback() {
        musicPlayer.beforeSetVolume = { musicManager.setVolume(URI, 0.2f, 0.3f) }

        musicManager.play(URI)

        kubriko.tickUntil { musicPlayer.playCount(URI) == 1 }
        assertEquals(0.2f to 0.3f, musicPlayer.volume(URI))
    }

    @Test
    fun aVolumeThatIsNotANumberPlaysSilently() {
        musicManager.setDefaultVolume(Float.NaN, 0.5f)
        musicManager.play(URI)
        kubriko.tickUntil { musicPlayer.playCount(URI) == 1 }
        assertEquals(0f to 0.5f, musicPlayer.volume(URI))

        musicManager.setVolume(URI, 0.5f, Float.NaN)

        assertEquals(0.5f to 0f, musicPlayer.volume(URI))
    }

    @Test
    fun aVolumeOutOfRangeReachesThePlayerAsTheNearestOneInIt() {
        musicManager.setDefaultVolume(2f, -1f)
        musicManager.play(URI)
        kubriko.tickUntil { musicPlayer.playCount(URI) == 1 }
        assertEquals(1f to 0f, musicPlayer.volume(URI))

        musicManager.setVolume(URI, -1f, 2f)

        assertEquals(0f to 1f, musicPlayer.volume(URI))
        assertEquals(-1f to 2f, musicManager.getVolume(URI))
    }

    @Test
    fun anUnloadedTrackIsDisposedEvenIfTheGameIsDisposedRightAfter() = assertDisposedAfter { musicManager.unload(URI) }

    @Test
    fun allUnloadedTracksAreDisposedEvenIfTheGameIsDisposedRightAfter() = assertDisposedAfter { musicManager.unloadAll() }

    private fun assertDisposedAfter(unload: () -> Unit) {
        musicManager.play(URI)
        kubriko.tickUntil { musicPlayer.playCount(URI) == 1 }

        unload()
        kubriko.dispose()

        assertEquals(1, musicPlayer.disposeCount(URI))
    }

    private class FakeMusicPlayer : MusicPlayer {
        private class Track {
            @Volatile
            var isPlaying = false

            @Volatile
            var isAtStart = true

            @Volatile
            var volume = 1f to 1f
            val pauseCount = AtomicInteger()
            val stopCount = AtomicInteger()
            val disposeCount = AtomicInteger()
            val playCount = AtomicInteger()
        }

        @Volatile
        var loadGate: CompletableDeferred<Unit>? = null

        /** Each of these runs once, in the middle of the call it is named after. */
        @Volatile
        var beforeStart: (() -> Unit)? = null

        @Volatile
        var afterStart: (() -> Unit)? = null

        @Volatile
        var beforeSetVolume: (() -> Unit)? = null
        private val tracks = ConcurrentHashMap<String, Track>()
        val preloadedUris: Set<String> get() = tracks.keys

        fun pauseCount(uri: String) = tracks[uri]?.pauseCount?.get() ?: 0

        fun stopCount(uri: String) = tracks[uri]?.stopCount?.get() ?: 0

        fun playCount(uri: String) = tracks[uri]?.playCount?.get() ?: 0

        fun disposeCount(uri: String) = tracks[uri]?.disposeCount?.get() ?: 0

        fun isAtStart(uri: String) = tracks[uri]?.isAtStart == true

        fun volume(uri: String) = tracks[uri]?.volume

        override suspend fun preload(uri: String): Any {
            val gate = loadGate
            return Track().also { tracks[uri] = it }.also { gate?.await() }
        }

        override suspend fun play(cachedMusic: Any, shouldLoop: Boolean, shouldRestart: Boolean) {
            cachedMusic as Track
            beforeStart?.also { beforeStart = null }?.invoke()
            cachedMusic.isAtStart = false
            cachedMusic.isPlaying = true
            cachedMusic.playCount.incrementAndGet()
            afterStart?.also { afterStart = null }?.invoke()
        }

        override fun isPlaying(cachedMusic: Any) = (cachedMusic as Track).isPlaying

        override fun pause(cachedMusic: Any) {
            cachedMusic as Track
            cachedMusic.isPlaying = false
            cachedMusic.pauseCount.incrementAndGet()
        }

        override fun stop(cachedMusic: Any) {
            cachedMusic as Track
            cachedMusic.isAtStart = true
            cachedMusic.isPlaying = false
            cachedMusic.stopCount.incrementAndGet()
        }

        override fun setVolume(cachedMusic: Any, leftVolume: Float, rightVolume: Float) {
            beforeSetVolume?.also { beforeSetVolume = null }?.invoke()
            (cachedMusic as Track).volume = leftVolume to rightVolume
        }

        override fun dispose(cachedMusic: Any) {
            (cachedMusic as Track).disposeCount.incrementAndGet()
        }

        override fun dispose() = Unit
    }

    private companion object {
        const val URI = "files/music/theme.mp3"
        const val OTHER_URI = "files/music/other.mp3"
    }
}
