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

import com.pandulapeter.kubriko.testFixtures.awaitCondition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.ByteArrayInputStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.SourceDataLine
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.AbstractLongTimeSource
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopMusicPlayerTest {

    private val realTimeScope = CoroutineScope(Job())
    private val writtenBytes = AtomicInteger()
    private val openedLines = mutableListOf<FakeMusicLine>()
    private var openAttempts = 0
    private val problems = CopyOnWriteArrayList<String>()

    /** How long opening a line keeps its thread, which passes on the track's clock and not in the virtual time. */
    private var attemptDurationInMilliseconds = 0L
    private var blockedMilliseconds = 0L

    /** How many more bytes the device takes before it is lost. */
    private var remainingBytes = Int.MAX_VALUE

    @AfterTest
    fun tearDown() = realTimeScope.cancel()

    @Test
    fun aDisposedTrackDoesNotStart() {
        val player = DesktopMusicPlayer(ByteArrayInputStream(silentTrack(frameCount = 1)))
        player.dispose()

        player.play(realTimeScope, shouldLoop = true, shouldRestart = false)

        assertFalse(player.isPlaying)
    }

    @Test
    fun aTrackIsPlayedToItsEnd() = runTest {
        val player = player(silentTrack(frameCount = 40))

        player.play(backgroundScope, shouldLoop = false, shouldRestart = false)
        runCurrent()

        assertFalse(player.isPlaying)
        assertEquals(40 * DECODED_FRAME_SIZE, writtenBytes.get())
        assertTrue(openedLines.single().isClosed)
        assertTrue(problems.isEmpty(), "$problems")
    }

    @Test
    fun aTrackWhoseDeviceIsLostIsHeardAgainFromWhereItIsByThen() = runTest {
        val player = player(silentTrack(frameCount = 4_000))
        remainingBytes = 10 * DECODED_FRAME_SIZE

        player.play(backgroundScope, shouldLoop = false, shouldRestart = false)
        advanceTimeBy(1.minutes)

        assertTrue(player.isPlaying)
        assertTrue(openedLines.all { it.isClosed })
        assertTrue(openAttempts in 40..80, "$openAttempts attempts in a minute")
        assertEquals(10 * DECODED_FRAME_SIZE, writtenBytes.getAndSet(0))
        assertEquals(1, problems.size, "$problems")

        remainingBytes = Int.MAX_VALUE
        advanceTimeBy(2.seconds)

        assertFalse(player.isPlaying)
        val heardSeconds = writtenBytes.get() / DECODED_FRAME_SIZE * FRAME_DURATION_IN_SECONDS
        assertTrue(heardSeconds in 4_000 * FRAME_DURATION_IN_SECONDS - 62..4_000 * FRAME_DURATION_IN_SECONDS - 59, "$heardSeconds s heard after a minute")
    }

    @Test
    fun aTrackEndsWhenItWouldHaveWithoutADevice() = runTest {
        val player = player(silentTrack(frameCount = 400))
        remainingBytes = 0

        player.play(backgroundScope, shouldLoop = false, shouldRestart = false)
        advanceTimeBy(10.seconds)
        assertTrue(player.isPlaying)

        advanceTimeBy(1.seconds)
        assertFalse(player.isPlaying)
        assertEquals(0, writtenBytes.get())
    }

    @Test
    fun aLoopedTrackGoesOnWithoutADeviceAtItsOwnPace() = runTest {
        val player = player(silentTrack(frameCount = 4))
        remainingBytes = 0

        player.play(backgroundScope, shouldLoop = true, shouldRestart = false)
        advanceTimeBy(1.minutes)

        assertTrue(player.isPlaying)
        assertTrue(openAttempts in 40..80, "$openAttempts attempts in a minute")
        assertEquals(1, problems.size, "$problems")
    }

    @Test
    fun aTrackPausedWhileThereIsNoDeviceDoesNotMoveOnUntilResumed() = runTest {
        val player = player(silentTrack(frameCount = 400))
        remainingBytes = 0
        player.play(backgroundScope, shouldLoop = false, shouldRestart = false)
        runCurrent()

        player.pause()
        advanceTimeBy(1.minutes)

        assertFalse(player.isPlaying)
        assertEquals(1, openAttempts)

        player.play(backgroundScope, shouldLoop = false, shouldRestart = false)
        advanceTimeBy(10.seconds)
        assertTrue(player.isPlaying)

        advanceTimeBy(1.seconds)
        assertFalse(player.isPlaying)
    }

    @Test
    fun aDeviceThatTakesLongToRefuseDoesNotSlowTheTrackDown() = assertPaceWithRefusalsOf(milliseconds = 500)

    @Test
    fun aDeviceThatTakesLongerToRefuseThanUntilTheNextAttemptDoesNotSlowTheTrackDown() = assertPaceWithRefusalsOf(milliseconds = 2_000)

    private fun assertPaceWithRefusalsOf(milliseconds: Long) = runTest {
        val player = player(silentTrack(frameCount = 400))
        remainingBytes = 0
        attemptDurationInMilliseconds = milliseconds

        player.play(backgroundScope, shouldLoop = false, shouldRestart = false)
        while (player.isPlaying && testScheduler.currentTime < 60_000) advanceTimeBy(100.milliseconds)

        val playedMilliseconds = testScheduler.currentTime + blockedMilliseconds
        assertTrue(playedMilliseconds in 10_400..10_600 + milliseconds, "$playedMilliseconds ms")
    }

    @Test
    fun aTrackStoppedWhileThereIsNoDeviceStopsAskingForOne() = runTest {
        val player = player(silentTrack(frameCount = 40))
        remainingBytes = 0
        player.play(backgroundScope, shouldLoop = true, shouldRestart = false)
        runCurrent()

        player.stop()
        advanceTimeBy(1.minutes)

        assertFalse(player.isPlaying)
        assertEquals(1, openAttempts)
    }

    @Test
    fun aLoopShorterThanTheBufferOfTheLineIsRepeatedOnOneLine() {
        val player = DesktopMusicPlayer(ByteArrayInputStream(silentTrack(frameCount = 1)), openLine = ::openLine)

        player.play(realTimeScope, shouldLoop = true, shouldRestart = false)
        awaitCondition { writtenBytes.get() >= 50 * DECODED_FRAME_SIZE }

        assertTrue(player.isPlaying)
        assertEquals(1, openAttempts)
    }

    @Test
    fun aLoopedTrackWithNothingToDecodeEnds() = assertLoopEnds(ByteArray(100_000))

    @Test
    fun anEmptyLoopedTrackEnds() = assertLoopEnds(ByteArray(0))

    private fun assertLoopEnds(track: ByteArray) {
        val player = DesktopMusicPlayer(ByteArrayInputStream(track), onProblem = problems::add, openLine = ::openLine)

        player.play(realTimeScope, shouldLoop = true, shouldRestart = false)

        awaitCondition { !player.isPlaying }
        assertEquals(1, problems.size, "$problems")
    }

    private fun TestScope.player(track: ByteArray) = DesktopMusicPlayer(
        inputStream = ByteArrayInputStream(track),
        onProblem = problems::add,
        dispatcher = StandardTestDispatcher(testScheduler),
        timeSource = object : AbstractLongTimeSource(DurationUnit.MILLISECONDS) {
            override fun read() = testScheduler.currentTime + blockedMilliseconds
        },
        openLine = ::openLine,
    )

    @Suppress("UNUSED_PARAMETER")
    private fun openLine(format: AudioFormat): SourceDataLine? {
        openAttempts++
        blockedMilliseconds += attemptDurationInMilliseconds
        if (remainingBytes == 0) return null
        return FakeMusicLine { byteCount ->
            val takenBytes = minOf(byteCount, remainingBytes)
            remainingBytes -= takenBytes
            writtenBytes.addAndGet(takenBytes)
            takenBytes
        }.also(openedLines::add).line
    }

    /** MPEG-1 Layer III, 128 kbps, 44.1 kHz, stereo: 417-byte frames whose side information is all zero. */
    private fun silentTrack(frameCount: Int) = ByteArray(FRAME_SIZE * frameCount).also { track ->
        repeat(frameCount) { index ->
            HEADER.forEachIndexed { offset, value -> track[index * FRAME_SIZE + offset] = value.toByte() }
        }
    }

    private companion object {
        const val FRAME_SIZE = 417
        const val DECODED_FRAME_SIZE = 1152 * 2 * 2
        const val FRAME_DURATION_IN_SECONDS = 1152 / 44_100.0
        val HEADER = intArrayOf(0xFF, 0xFB, 0x90, 0x00)
    }
}
