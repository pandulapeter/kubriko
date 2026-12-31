/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.played

import androidx.compose.ui.input.key.Key
import com.example.playable.generated.Beacon
import com.example.playable.generated.Dozer
import com.example.playable.generated.Dreamer
import com.example.playable.generated.Rouser
import com.example.playable.generated.Stone
import com.example.playable.generated.Swallow
import com.example.playable.generated.Visitor
import com.example.playable.generated.Watchman
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Plays the Actors that sleep far off screen (`SleepingTypes`), moving the camera away from them and back.
 */
class SleepingTest {

    @Test
    fun anActorFarOffScreenDoesNothingAndThenGoesOnFromWhereItStopped() = playableGameTest {
        val dreamer = place(Dreamer.metadata)
        dreamer.order = 1f
        advanceFrames(20)
        lookAway()
        val frames = dreamer.frames
        advanceFrames(200)
        assertEquals(frames, dreamer.frames)
        assertEquals(0f, dreamer.naps)
        assertEquals(0f, dreamer.rings)
        assertNoFrameAllocates()
        lookBack()
        assertEquals(0f, dreamer.naps, "The time it slept doesn't count.")
        assertEquals(0f, dreamer.rings)
        advanceUntil { dreamer.naps == 1f }
        advanceUntil { dreamer.rings == 1f }
        assertEquals(NAP_FRAMES, dreamer.frames, 2f)
    }

    @Test
    fun nothingButACustomEventReachesOneAsleep() = playableGameTest {
        val dreamer = place(Dreamer.metadata)
        val stone = place(Stone.metadata, x = 500f)
        lookAway()
        val rouser = place(Rouser.metadata)
        val other = place(Rouser.metadata, x = 500f)
        val before = stone.bumps
        val rousersBefore = rouser.bumps
        press(Key.Spacebar)
        advanceFrames()
        release(Key.Spacebar)
        rouser.order = 1f
        advanceFrames(5)
        assertEquals(listOf(0f, 0f, 1f), listOf(dreamer.bumps, dreamer.presses, dreamer.calls))
        assertEquals(before, stone.bumps)
        assertEquals(6f, rouser.bumps - rousersBefore, 1f, "The one that is awake still hits it.")
        assertEquals(1f, rouser.dreamers, "It is still counted.")
        assertNoFrameAllocates()
        lookBack()
        val bumps = dreamer.bumps
        press(Key.Spacebar)
        advanceFrames()
        release(Key.Spacebar)
        advanceFrames()
        assertEquals(1f, dreamer.presses)
        assertEquals(bumps + 2f, dreamer.bumps)
        assertEquals(true, stone.bumps > before)
        remove(rouser, other)
    }

    @Test
    fun aKeyLetGoWhileAsleepIsNotReleasedLater() = playableGameTest {
        val dreamer = place(Dreamer.metadata)
        advanceFrames()
        press(Key.Spacebar)
        advanceFrames()
        lookAway()
        release(Key.Spacebar)
        press(Key.Spacebar)
        advanceFrames()
        lookBack()
        release(Key.Spacebar)
        advanceFrames()
        assertEquals(1f to 0f, dreamer.presses to dreamer.releases)
        press(Key.Spacebar)
        advanceFrames()
        release(Key.Spacebar)
        advanceFrames()
        assertEquals(2f to 1f, dreamer.presses to dreamer.releases)
    }

    @Test
    fun oneFallingAsleepLeavesReachAndIsOfferedAgainOnceAwake() = playableGameTest {
        val dreamer = place(Dreamer.metadata)
        val visitor = place(Visitor.metadata, x = 100f)
        advanceFrames(2)
        assertEquals("Wake", visitor.offer)
        lookAway()
        assertEquals("", visitor.offer)
        assertEquals(1f to 1f, dreamer.arrivals to dreamer.departures)
        lookBack()
        assertEquals("Wake", visitor.offer)
        assertEquals(2f to 1f, dreamer.arrivals to dreamer.departures)
    }

    @Test
    fun oneThatComesNearTheScreenAsItStartsIsAwakeFromThen() = playableGameTest {
        advanceFrames()
        val swallow = place(Swallow.metadata, x = AWAY)
        press(Key.Spacebar)
        advanceFrames()
        assertEquals(1f to 1f, swallow.frames to swallow.presses)
        val dreamer = unplaced(Dreamer.metadata, x = AWAY)
        placeTogether(dreamer, unplaced(Beacon.metadata))
        advanceFrames()
        assertEquals(1f, dreamer.frames, "The camera came to it.")
    }

    @Test
    fun oneThatStartsFarOffScreenFallsAsleep() = playableGameTest {
        val dreamer = place(Dreamer.metadata, x = AWAY)
        advanceFrames(10)
        val frames = dreamer.frames
        advanceFrames(50)
        assertEquals(frames, dreamer.frames)
    }

    @Test
    fun onlyTheMembersOfAFamilyThatSleepDo() = playableGameTest {
        val watchman = place(Watchman.metadata)
        val dozer = place(Dozer.metadata)
        advanceFrames(5)
        lookAway()
        val before = watchman.frames to dozer.frames
        advanceFrames(50)
        assertEquals(before.first + 50f to before.second, watchman.frames to dozer.frames)
    }

    private fun GameTest.lookAway() = lookAt(AWAY)

    private fun GameTest.lookBack() = lookAt(0f)

    /**
     * Moves the camera, and plays on until Kubriko, which looks for the Actors near the screen now and then, noticed.
     */
    private fun GameTest.lookAt(x: Float) {
        manager<ViewportManager>().setCameraPosition(SceneOffset(x.sceneUnit, 0f.sceneUnit))
        advanceFrames(10)
    }

    private companion object {
        const val AWAY = 50_000f
        const val NAP_FRAMES = 500f / 16
    }
}
