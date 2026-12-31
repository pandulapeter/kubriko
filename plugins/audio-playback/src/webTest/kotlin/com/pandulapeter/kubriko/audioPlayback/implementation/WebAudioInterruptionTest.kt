/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.kubriko.audioPlayback.implementation

import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.test.runTest
import org.w3c.dom.events.Event
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Plays through contexts whose state the test sets, as no browser but Safari interrupts them. */
class WebAudioInterruptionTest {

    @BeforeTest
    fun setUp() = replaceAudioContext()

    @AfterTest
    fun tearDown() = restoreAudioContext()

    private fun whilePlaying(block: (WebMusicPlayer) -> Unit) = runTest {
        val player = WebMusicPlayer.load(SILENCE)!!
        player.play(shouldLoop = true, shouldRestart = false)
        try {
            block(player)
        } finally {
            player.dispose()
        }
    }

    private fun makeGesture() {
        window.dispatchEvent(Event("pointerup"))
    }

    private fun assertResumedByGestureOnceItIs(state: String) = whilePlaying {
        makeGesture()
        assertEquals(0, resumeCount(), "A running context was resumed")

        setAudioContextState(state)
        makeGesture()

        assertEquals(1, resumeCount(), "The music stays silent while $state")
    }

    @Test
    fun aGestureResumesMusicWhileItIsInterrupted() = assertResumedByGestureOnceItIs("interrupted")

    @Test
    fun aGestureResumesMusicThatAnInterruptionLeftSuspended() = assertResumedByGestureOnceItIs("suspended")

    @Test
    fun aGestureDoesNotResumeMusicPausedDuringAnInterruption() = whilePlaying { player ->
        setAudioContextState("interrupted")
        player.pause()

        makeGesture()

        assertEquals(0, resumeCount())
    }

    @Test
    fun musicThatAnInterruptionLeftSuspendedIsResumedAtOnce() = whilePlaying {
        changeAudioContextState("interrupted")
        assertEquals(0, resumeCount(), "The music was resumed while the system held the audio")

        changeAudioContextState("suspended")

        assertEquals(1, resumeCount(), "The music stays silent until the next gesture")
    }

    @Test
    fun musicIsResumedAsThePageComesBackIntoView() = whilePlaying {
        setAudioContextState("interrupted")

        document.dispatchEvent(Event("visibilitychange"))

        assertEquals(1, resumeCount(), "The music stays silent until the next gesture")
    }

    @Test
    fun musicPausedDuringAnInterruptionStaysPausedAsItEnds() = whilePlaying { player ->
        changeAudioContextState("interrupted")
        player.pause()

        changeAudioContextState("suspended")
        document.dispatchEvent(Event("visibilitychange"))

        assertEquals(0, resumeCount())
    }

    private companion object {
        /** Ten milliseconds of a WAV file. */
        const val SILENCE = "data:audio/wav;base64," +
            "UklGRnQAAABXQVZFZm10IBAAAAABAAEAQB8AAEAfAAABAAgAZGF0YVAAAACAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICA" +
            "gICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgA=="
    }
}

/** The state belongs to the context made last, which is the one that plays. */
private fun replaceAudioContext(): Unit = js(
    """{
        const original = globalThis.AudioContext;
        globalThis.originalAudioContext = original;
        globalThis.AudioContext = class extends original {
            constructor() {
                super();
                this.fakeState = "running";
                this.resumeCount = 0;
                globalThis.lastAudioContext = this;
            }
            get state() { return this.fakeState; }
            resume() {
                this.resumeCount++;
                return Promise.resolve();
            }
        };
    }""",
)

private fun restoreAudioContext(): Unit = js(
    """{
        globalThis.AudioContext = globalThis.originalAudioContext;
        delete globalThis.originalAudioContext;
        delete globalThis.lastAudioContext;
    }""",
)

private fun setAudioContextState(state: String): Unit = js("{ globalThis.lastAudioContext.fakeState = state; }")

/** Tells of it, as a browser does. */
private fun changeAudioContextState(state: String): Unit =
    js("{ globalThis.lastAudioContext.fakeState = state; globalThis.lastAudioContext.dispatchEvent(new Event('statechange')); }")

private fun resumeCount(): Int = js("globalThis.lastAudioContext.resumeCount")
