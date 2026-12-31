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

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import java.util.concurrent.CountDownLatch
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.LineUnavailableException
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class CachedSoundTest {

    private fun soundWhoseFormatNoClipAccepts(isClipSupported: Boolean) = CachedSound.create(
        audioData = ByteArray(64),
        audioFormat = AudioFormat(44_100f, 16, 1, true, false),
        maxSimultaneousStreams = 3,
        isClipSupported = { isClipSupported },
        newClip = { fakeLine { name, _ -> if (name == "open") throw LineUnavailableException() else null } },
    )

    @Test
    fun soundWhoseFormatNoClipAcceptsIsAFailedLoad() = assertNull(soundWhoseFormatNoClipAccepts(isClipSupported = true))

    @Test
    fun soundLoadedWithoutAnAudioDeviceIsNotAFailedLoad() {
        val cachedSound = soundWhoseFormatNoClipAccepts(isClipSupported = false)

        assertNotNull(cachedSound)
        assertFalse(cachedSound.play(volume = 1f))
    }

    @Test
    fun aSoundPlaysOnlyAsManyTimesAtOnceAsItHasClips() {
        val clips = List(2) { FakeClip() }
        val sound = unwatchedSound(clips)

        assertEquals(listOf(true, true, false), List(3) { sound.play(volume = 1f) })
        assertEquals(listOf(1, 1), clips.map { it.startCount })
    }

    @Test
    fun aDisposedSoundDoesNotPlay() {
        val fakeClip = FakeClip()
        val sound = unwatchedSound(listOf(fakeClip))
        sound.dispose()

        assertFalse(sound.play(volume = 1f))
        assertEquals(0, fakeClip.startCount)
    }

    @Test
    fun everyClipIsClosedWhenDisposeRacesAPlay() = repeat(2000) {
        val clips = List(2) { FakeClip() }
        val sound = unwatchedSound(clips)
        val start = CountDownLatch(1)
        val player = thread { start.await(); sound.play(volume = 1f) }
        val disposer = thread { start.await(); sound.dispose() }
        start.countDown()
        player.join()
        disposer.join()

        assertTrue(clips.all { it.isClosed })
        assertFalse(clips.any { it.wasStartedAfterClosing })
    }

    @Test
    fun aClipThatStandsStillIsReplacedAlongWithTheIdleOnes() = runTest {
        val lostClips = List(2) { FakeClip(readFramePosition = { 500L }) }
        val openedClips = mutableListOf<FakeClip>()
        val sound = cachedSound(lostClips, openClip = { FakeClip().also(openedClips::add) })
        assertTrue(sound.play(volume = 1f))

        advanceTimeBy(8.seconds)

        assertTrue(lostClips.all { it.isClosed })
        assertEquals(listOf(true, true, false), List(3) { sound.play(volume = 1f) })
        assertEquals(listOf(1, 1), openedClips.map { it.startCount })
    }

    @Test
    fun aSoundThatStandsStillForAWhileIsNotCut() = runTest {
        val clip = FakeClip(readFramePosition = { 500L })
        val sound = cachedSound(listOf(clip), duration = 1.minutes, openClip = { fail("Opened another clip") })
        assertTrue(sound.play(volume = 1f))

        advanceTimeBy(1.minutes)

        assertFalse(clip.isClosed)
        assertFalse(sound.play(volume = 1f))
    }

    @Test
    fun aSoundThatGoesOnPastItsEndIsNotCut() = runTest {
        var framePosition = 0L
        val clip = FakeClip(readFramePosition = { framePosition++ })
        val sound = cachedSound(listOf(clip), openClip = { fail("Opened another clip") })
        assertTrue(sound.play(volume = 1f))

        advanceTimeBy(10.minutes)

        assertFalse(clip.isClosed)
    }

    @Test
    fun aSoundThatGoesOnAfterTheClockPassedItsEndIsNotCut() = runTest {
        // As after the sleep of a computer whose clock runs on meanwhile.
        val clip = FakeClip(readFramePosition = { if (testScheduler.currentTime < 5_000) 500L else testScheduler.currentTime })
        val sound = cachedSound(listOf(clip), openClip = { fail("Opened another clip") })
        assertTrue(sound.play(volume = 1f))

        advanceTimeBy(1.minutes)

        assertFalse(clip.isClosed)
    }

    @Test
    fun aSoundWithoutASingleFrameIsNeverPlayed() {
        val sound = CachedSound.create(ByteArray(0), AudioFormat(44_100f, 16, 1, true, false), maxSimultaneousStreams = 1)

        assertNotNull(sound)
        assertFalse(sound.play(volume = 1f))
    }

    @Test
    fun aSoundPlayedOverAndOverIsNotCutForBeingAtTheSamePositionAgain() = runTest {
        val clip = FakeClip(readFramePosition = { 500L })
        val sound = cachedSound(listOf(clip), openClip = { fail("Opened another clip") })

        repeat(100) {
            assertTrue(sound.play(volume = 1f))
            advanceTimeBy(1_500.milliseconds)
            clip.reachEnd()
        }

        assertFalse(clip.isClosed)
    }

    @Test
    fun aSoundPlaysAgainOnceADeviceIsBackWithoutAskingForOneOnEveryPlay() = runTest {
        var attemptCount = 0
        var openedClip: FakeClip? = null
        val sound = cachedSound(
            clips = listOf(FakeClip()),
            openClip = {
                attemptCount++
                openedClip
            },
        )
        repeat(60 * 60) {
            sound.play(volume = 1f)
            advanceTimeBy(16.milliseconds)
        }
        assertTrue(attemptCount in 10..60, "$attemptCount attempts in a minute")

        openedClip = FakeClip()
        repeat(2) {
            sound.play(volume = 1f)
            advanceTimeBy(6.seconds)
        }

        assertTrue(sound.play(volume = 1f))
    }

    @Test
    fun aClipOpenedForASoundDisposedInTheMeantimeIsClosed() = runTest {
        val openedClip = FakeClip()
        lateinit var sound: CachedSound
        sound = cachedSound(
            clips = emptyList(),
            missingClipCount = 1,
            openClip = {
                sound.dispose()
                openedClip
            },
        )
        sound.play(volume = 1f)

        advanceTimeBy(3.seconds)

        assertTrue(openedClip.isClosed)
    }

    @Test
    fun nothingWatchesASoundThatIsNotPlaying() = runTest {
        val clip = FakeClip()
        val sound = cachedSound(listOf(clip))
        sound.play(volume = 1f)
        clip.reachEnd()

        advanceTimeBy(3.seconds)

        assertTrue(backgroundScope.coroutineContext.job.children.none())
    }

    private fun TestScope.cachedSound(
        clips: List<FakeClip>,
        missingClipCount: Int = 0,
        duration: Duration = 1.seconds,
        openClip: () -> FakeClip? = { null },
    ) = CachedSound(
        clips = clips.map { it.clip },
        missingClipCount = missingClipCount,
        duration = duration,
        scope = backgroundScope,
        timeSource = testTimeSource,
        openClip = { openClip()?.clip },
    )

    private fun unwatchedSound(clips: List<FakeClip>) = CachedSound(
        clips = clips.map { it.clip },
        missingClipCount = 0,
        duration = 1.seconds,
        scope = CoroutineScope(StandardTestDispatcher()),
        openClip = { null },
    )
}
