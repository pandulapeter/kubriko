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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import java.io.ByteArrayInputStream
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.SourceDataLine
import kotlin.coroutines.CoroutineContext
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopMusicPlayerTest {

    private val realTimeScope = CoroutineScope(Job())
    private val writtenBytes = AtomicInteger()
    private val openedLines = mutableListOf<FakeMusicLine>()
    private var openAttempts = 0
    private val problems = CopyOnWriteArrayList<String>()

    private var attemptDuration = Duration.ZERO

    /** Called after the line took any samples. */
    private var onWritten: () -> Unit = {}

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
    fun aDeviceThatTakesLongToRefuseDoesNotSlowTheTrackDown() = assertPaceWithRefusalsAfter(500.milliseconds)

    @Test
    fun aDeviceThatTakesLongerToRefuseThanUntilTheNextAttemptDoesNotSlowTheTrackDown() = assertPaceWithRefusalsAfter(2.seconds)

    @Test
    fun aDeviceThatTakesAsLongAsTheTrackToRefuseHoldsUpNothingButItsStart() = assertPaceWithRefusalsAfter(12.seconds, startDelay = 5.seconds)

    private fun assertPaceWithRefusalsAfter(duration: Duration, startDelay: Duration = duration) = runTest {
        val player = player(silentTrack(frameCount = 400))
        remainingBytes = 0
        attemptDuration = duration

        player.play(backgroundScope, shouldLoop = false, shouldRestart = false)
        while (player.isPlaying && testScheduler.currentTime < 60_000) advanceTimeBy(100.milliseconds)

        val playedFor = testScheduler.currentTime.milliseconds - startDelay
        assertTrue(playedFor in 10_400.milliseconds..10_600.milliseconds, "$playedFor")
    }

    @Test
    fun aLineThatOpensLateIsHeardFromWhereTheTrackIsByThen() = runTest {
        val player = player(silentTrack(frameCount = 400))
        attemptDuration = 8.seconds

        player.play(backgroundScope, shouldLoop = false, shouldRestart = false)
        advanceTimeBy(9.seconds)

        assertFalse(player.isPlaying)
        val heardSeconds = writtenBytes.get() / DECODED_FRAME_SIZE * FRAME_DURATION_IN_SECONDS
        assertTrue(heardSeconds in 7.3..7.5, "$heardSeconds s heard of the 10.4 with 3 s of silence")
    }

    @Test
    fun aLineThatOpensAfterTheTrackWasStoppedIsClosed() = runTest {
        val player = player(silentTrack(frameCount = 40))
        attemptDuration = 3.seconds
        player.play(backgroundScope, shouldLoop = true, shouldRestart = false)
        advanceTimeBy(1.seconds)

        player.stop()
        advanceTimeBy(10.seconds)

        assertTrue(openedLines.single().isClosed)
        assertEquals(0, writtenBytes.get())
    }

    @Test
    fun aTrackWhoseDeviceIsLostWhileItsEndIsHeardStillEnds() = runTest {
        val deviceDispatcher = HangingDispatcher(StandardTestDispatcher(testScheduler))
        val player = player(silentTrack(frameCount = 40), deviceDispatcher)
        onWritten = { deviceDispatcher.isHanging = writtenBytes.get() == 40 * DECODED_FRAME_SIZE }

        player.play(backgroundScope, shouldLoop = false, shouldRestart = false)
        advanceTimeBy(1.seconds)
        assertTrue(player.isPlaying)

        advanceTimeBy(10.seconds)
        assertFalse(player.isPlaying)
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

    /** Runs nothing more once [isHanging], as if every call to the device kept its thread for good. */
    private class HangingDispatcher(private val dispatcher: CoroutineDispatcher) : CoroutineDispatcher() {
        var isHanging = false

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            if (!isHanging) dispatcher.dispatch(context, block)
        }
    }

    private fun TestScope.player(
        track: ByteArray,
        deviceDispatcher: CoroutineDispatcher = StandardTestDispatcher(testScheduler),
    ) = DesktopMusicPlayer(
        inputStream = ByteArrayInputStream(track),
        onProblem = problems::add,
        dispatcher = StandardTestDispatcher(testScheduler),
        timeSource = testTimeSource,
        deviceDispatcher = deviceDispatcher,
        openLine = ::openLine,
    )

    @Suppress("UNUSED_PARAMETER")
    private suspend fun openLine(format: AudioFormat): SourceDataLine? {
        openAttempts++
        delay(attemptDuration)
        if (remainingBytes == 0) return null
        return FakeMusicLine { byteCount ->
            val takenBytes = minOf(byteCount, remainingBytes)
            remainingBytes -= takenBytes
            writtenBytes.addAndGet(takenBytes)
            onWritten()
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
