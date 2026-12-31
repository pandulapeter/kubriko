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

import com.example.playable.generated.Runner
import com.example.playable.generated.Ticker
import com.example.playable.generated.Walker
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Plays the types of `FrameTimeTypes`: how far a frame moves an Actor, by its velocity and by a moving Block, and how
 * often a routine's Wait ends, each beside a Timer counting the same time.
 */
class FrameTimeTest {

    @Test
    fun aSlowFrameRateMovesActorsAsFarAsTheirTime() = playableGameTest(frameDurationInMilliseconds = SLOW_FRAME) {
        val runner = unplaced(Runner.metadata)
        val walker = unplaced(Walker.metadata)
        placeTogether(runner, walker)
        advanceBy(500)
        assertEquals(50f, runner.body.position.x.raw, TOLERANCE, "Ten frames of 50 ms at 100 a second.")
        assertEquals(50f, walker.body.position.x.raw, TOLERANCE)
        advanceBy(1_000)
        assertEquals(SceneOffset.Zero, runner.velocity, "Its Timer stopped it.")
        assertEquals(95f, runner.body.position.x.raw, TOLERANCE, "In step with its Timer: every frame of its second but the last, whose Timer stops it before it moves.")
        assertNoFrameAllocates()
        assertEquals(95f, runner.body.position.x.raw, TOLERANCE)
    }

    @Test
    fun aHitchMovesActorsNoFurtherThanATenthOfASecond() = playableGameTest(frameDurationInMilliseconds = HITCH) {
        val runner = unplaced(Runner.metadata)
        val walker = unplaced(Walker.metadata)
        placeTogether(runner, walker)
        advanceFrames()
        assertEquals(10f, runner.body.position.x.raw, TOLERANCE)
        assertEquals(10f, walker.body.position.x.raw, TOLERANCE)
        assertNoFrameAllocates()
        assertEquals(SceneOffset.Zero, runner.velocity)
    }

    @Test
    fun aRoutinesWaitsKeepInStepWithATimerOfTheSameLength() = playableGameTest {
        val ticker = place(Ticker.metadata)
        advanceBy(10_000)
        assertEquals(100f, ticker.timerTicks)
        assertEquals(99f, ticker.ticks, "A Wait ending after its time carries the rest into the next, as the Timer does; the first starts a frame later.")
        assertNoFrameAllocates()
    }

    private companion object {
        const val SLOW_FRAME = 50
        const val HITCH = 250
        const val TOLERANCE = 0.001f
    }
}
