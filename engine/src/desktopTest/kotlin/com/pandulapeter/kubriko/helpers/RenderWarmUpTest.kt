/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.helpers

import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class RenderWarmUpTest {

    private var now = 0L
    private val warmUp = RenderWarmUp(
        imperceptibleFrameWork = 1.milliseconds,
        maximumDuration = 5.seconds,
        clock = { now },
    )

    /** One frame that took [workInMilliseconds] and [frameInMilliseconds] of wall time in all. */
    private fun frame(workInMilliseconds: Long, frameInMilliseconds: Long = 16, hasDrawn: Boolean = true) {
        warmUp.measure { now += workInMilliseconds * 1_000_000 }
        now += (frameInMilliseconds - workInMilliseconds) * 1_000_000
        warmUp.commitFrame(hasDrawn)
    }

    @Test
    fun `a cost already imperceptible ends the wait after one window`() {
        repeat(RenderWarmUp.WINDOW_FRAMES - 1) { frame(workInMilliseconds = 0) }
        assertFalse(warmUp.isWarm.value)

        frame(workInMilliseconds = 0)

        assertTrue(warmUp.isWarm.value)
        assertFalse(warmUp.isMeasuring)
    }

    @Test
    fun `a falling cost keeps the wait up until it plateaus`() {
        var work = 12L
        var frames = 0
        while (!warmUp.isWarm.value && frames < 200) {
            frame(workInMilliseconds = work)
            frames++
            if (frames % 20 == 0 && work > 6) work -= 2
        }

        assertTrue(warmUp.isWarm.value)
        assertTrue(work <= 6, "The wait ended while the cost was still falling, at $work ms.")
    }

    @Test
    fun `frames that drew nothing neither count nor start the deadline`() {
        repeat(1_000) { frame(workInMilliseconds = 10, frameInMilliseconds = 100, hasDrawn = false) }
        assertFalse(warmUp.isWarm.value)

        repeat(RenderWarmUp.WINDOW_FRAMES) { frame(workInMilliseconds = 0) }

        assertTrue(warmUp.isWarm.value)
    }

    @Test
    fun `a cost that never settles ends the wait at the deadline`() {
        var frames = 0
        while (!warmUp.isWarm.value) {
            frame(workInMilliseconds = 10L + frames % 3 * 5, frameInMilliseconds = 100)
            frames++
        }

        assertEquals(51, frames)
    }

    @Test
    fun `the settled cost is unknown while measuring and known by the time the wait ends`() {
        repeat(RenderWarmUp.WINDOW_FRAMES * 2) { frame(workInMilliseconds = 8) }

        assertTrue(warmUp.isMeasuring)
        assertNull(warmUp.settledFrameWorkInMilliseconds)

        while (warmUp.isMeasuring) frame(workInMilliseconds = 8)

        assertEquals(8f, warmUp.settledFrameWorkInMilliseconds)
    }

    @Test
    fun `an imperceptible cost is reported as it was when the wait ended`() {
        repeat(RenderWarmUp.WINDOW_FRAMES) { frame(workInMilliseconds = if (it == 0) 6 else 0) }

        assertTrue(warmUp.isWarm.value)
        assertEquals(6f / RenderWarmUp.WINDOW_FRAMES, warmUp.settledFrameWorkInMilliseconds)

        frame(workInMilliseconds = 10)

        assertEquals(6f / RenderWarmUp.WINDOW_FRAMES, warmUp.settledFrameWorkInMilliseconds)
    }

    @Test
    fun `the deadline settles on the cheapest full window`() {
        repeat(RenderWarmUp.WINDOW_FRAMES) { frame(workInMilliseconds = 10, frameInMilliseconds = 100) }
        while (warmUp.isMeasuring) frame(workInMilliseconds = 20, frameInMilliseconds = 100)

        assertEquals(10f, warmUp.settledFrameWorkInMilliseconds)
    }

    @Test
    fun `a deadline before a full window leaves the settled cost unknown`() {
        while (warmUp.isMeasuring) frame(workInMilliseconds = 10, frameInMilliseconds = 1_000)

        assertTrue(warmUp.isWarm.value)
        assertNull(warmUp.settledFrameWorkInMilliseconds)
    }

    @Test
    fun `measuring stops once warm`() {
        repeat(RenderWarmUp.WINDOW_FRAMES) { frame(workInMilliseconds = 0) }
        var hasRun = false

        val result = warmUp.measure { hasRun = true; 42 }
        warmUp.commitFrame(hasDrawn = true)

        assertTrue(hasRun)
        assertEquals(42, result)
        assertTrue(warmUp.isWarm.value)
    }

    @Test
    fun `measuring a frame allocates nothing`() {
        val bytes = measureAllocatedBytesPerRun {
            warmUp.measure { now += 20_000_000 }
            warmUp.commitFrame(hasDrawn = false)
        }

        assertTrue(warmUp.isMeasuring)
        assertTrue(bytes < 1, "Measuring a frame allocated $bytes bytes.")
    }
}
