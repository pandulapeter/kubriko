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

import java.lang.reflect.Proxy
import java.util.concurrent.CountDownLatch
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.Line
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CachedSoundTest {

    @Test
    fun soundWhoseFormatNoClipAcceptsIsAFailedLoad() {
        val cachedSound = CachedSound.create(
            audioData = ByteArray(9 * 64),
            audioFormat = AudioFormat(AudioFormat.Encoding.ULAW, 8000f, 8, 9, 9, 8000f, false),
            maxSimultaneousStreams = 3,
        )

        if (AudioSystem.isLineSupported(Line.Info(Clip::class.java))) {
            assertNull(cachedSound)
        } else {
            assertNotNull(cachedSound)
            assertFalse(cachedSound.play(volume = 1f))
        }
    }

    @Test
    fun aSoundPlaysOnlyAsManyTimesAtOnceAsItHasClips() {
        val clips = List(2) { FakeClip() }
        val sound = CachedSound(clips.map { it.clip })

        assertEquals(listOf(true, true, false), List(3) { sound.play(volume = 1f) })
        assertTrue(clips.all { it.isStarted })
    }

    @Test
    fun aDisposedSoundDoesNotPlay() {
        val fakeClip = FakeClip()
        val sound = CachedSound(listOf(fakeClip.clip))
        sound.dispose()

        assertFalse(sound.play(volume = 1f))
        assertFalse(fakeClip.isStarted)
    }

    @Test
    fun everyClipIsClosedWhenDisposeRacesAPlay() = repeat(2000) {
        val clips = List(2) { FakeClip() }
        val sound = CachedSound(clips.map { it.clip })
        val start = CountDownLatch(1)
        val player = thread { start.await(); sound.play(volume = 1f) }
        val disposer = thread { start.await(); sound.dispose() }
        start.countDown()
        player.join()
        disposer.join()

        assertTrue(clips.all { it.isClosed })
        assertFalse(clips.any { it.wasStartedAfterClosing })
    }

    private class FakeClip {
        @Volatile
        var isStarted = false
            private set

        @Volatile
        var isClosed = false
            private set

        @Volatile
        var wasStartedAfterClosing = false
            private set

        val clip = Proxy.newProxyInstance(Clip::class.java.classLoader, arrayOf(Clip::class.java)) { proxy, method, arguments ->
            when (method.name) {
                "start" -> {
                    isStarted = true
                    wasStartedAfterClosing = isClosed
                    null
                }
                "close" -> {
                    isClosed = true
                    null
                }
                "isControlSupported" -> false
                "equals" -> proxy === arguments[0]
                "hashCode" -> System.identityHashCode(proxy)
                else -> null
            }
        } as Clip
    }
}
