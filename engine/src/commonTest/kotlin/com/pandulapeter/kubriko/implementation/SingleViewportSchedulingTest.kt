/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.implementation

import com.pandulapeter.kubriko.implementation.FrameTickScheduler.Companion.NO_TICK
import com.pandulapeter.kubriko.implementation.FrameTickScheduler.Companion.RE_ANCHOR
import com.pandulapeter.kubriko.types.TargetFrameRate
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** A viewport that is alone on its [TickTimeline] ticks and sleeps as if it had a timeline of its own, whatever its frame times. */
class SingleViewportSchedulingTest {

    @Test
    fun aSingleViewportTicksAndSleepsAsTheReferenceDoes() = repeat(2_000) { seed ->
        val random = Random(seed)
        val scheduler = FrameTickScheduler()
        val reference = ReferenceScheduler(isConfirmingIntervals = true)
        val period = listOf(4L, 8L, 16L, 17L, 300L).random(random)
        val isTargetChanging = random.nextInt(4) == 0
        var target = TARGETS.random(random)
        var time = random.nextLong(10_000)
        var clock = 0L
        repeat(300) { step ->
            val name = "Seed $seed, step $step, $target"
            if (isTargetChanging && random.nextInt(30) == 0) target = TARGETS.random(random)
            if (random.nextInt(40) == 0) {
                scheduler.onResumed()
                reference.onResumed()
            }
            val now = clock + random.nextLong(5)
            val sleep = reference.sleepBeforeNextFrame(now, target)
            assertEquals(sleep, scheduler.sleepBeforeNextFrame(now, target), "$name: sleep")
            if (sleep > 0L) {
                scheduler.onSlept(sleep)
                reference.onSlept(sleep)
            }
            time = when (random.nextInt(20)) {
                0 -> time
                1 -> time - random.nextLong(40)
                2 -> time - random.nextLong(5_000)
                3 -> time + sleep + 1_990 + random.nextLong(20)
                4 -> time + random.nextLong(6_000)
                else -> time + sleep + period + random.nextLong(2)
            }.coerceAtLeast(0L)
            clock = now + sleep + random.nextLong(20)
            val canTick = random.nextInt(15) != 0
            assertEquals(
                reference.onFrame(time, clock, canTick, target),
                scheduler.onFrame(time, clock, canTick, target),
                "$name: frame at $time",
            )
        }
    }

    /** As long as the game's work makes the loop miss no frame, confirming the panel's interval changes no rate. */
    @Test
    fun onAPanelThatMissesNoFrameTheRateIsWhatItIsWithoutConfirmingIntervals() {
        for (refreshRate in listOf(30, 48, 60, 75, 90, 120, 144)) {
            val targets = listOf(1, 10, 24, 30, 45, 60, 90, 120).map { TargetFrameRate.Limit(it) } +
                    listOf(1, 2, 3, 4, 5).map { TargetFrameRate.DisplayDivider(it) } +
                    TargetFrameRate.DisplayDefault
            for (target in targets) {
                val scheduler = FrameTickScheduler()
                val ticks = countTicks(refreshRate, target, scheduler::onFrame, scheduler::sleepBeforeNextFrame, scheduler::onSlept)
                val reference = ReferenceScheduler(isConfirmingIntervals = false)
                val expected = countTicks(refreshRate, target, reference::onFrame, reference::sleepBeforeNextFrame, reference::onSlept)
                assertEquals(expected, ticks, "$target at $refreshRate Hz")
            }
        }
    }

    /** The ticks of 20 seconds, in which every frame awaited is the panel's next one. */
    private fun countTicks(
        refreshRate: Int,
        target: TargetFrameRate,
        onFrame: (Long, Long, Boolean, TargetFrameRate) -> Int,
        sleepBeforeNextFrame: (Long, TargetFrameRate) -> Long,
        onSlept: (Long) -> Unit,
    ): Int {
        var frame = 0
        var ticks = 0
        while (frame < refreshRate * 20) {
            val time = frame * 1_000L / refreshRate
            if (onFrame(time, time, true, target) >= 0) ticks++
            val sleep = sleepBeforeNextFrame(time, target)
            if (sleep > 0L) onSlept(sleep)
            frame++
            while (frame * 1_000L / refreshRate <= time + sleep) frame++
        }
        return ticks
    }

    /**
     * `FrameTickScheduler` as it was when every loop kept a timeline of its own, which a single viewport still has to match.
     *
     * @param isConfirmingIntervals Whether a gap after a tick only counts as the panel's interval once the next one confirms it.
     */
    private class ReferenceScheduler(private val isConfirmingIntervals: Boolean) {
        private var unconfirmedInterval = 0
        private var hasLastFrameWorked = false
        private var lastFrameTime = -1L
        private var lastProcessedFrameTime = -1L
        private var phaseInMilliseconds = 0f
        private var displayFramesSinceTick = 0
        private var displayFrameInterval = 0f
        private var intervalMeasuredAtInMilliseconds = -1L
        private var hasSkippedDisplayFrames = false
        private var lastSleepInMilliseconds = 0L
        private var lastFrameProcessedAtInMilliseconds = 0L

        fun onFrame(
            frameTimeInMilliseconds: Long,
            processedAtInMilliseconds: Long,
            canTick: Boolean,
            targetFrameRate: TargetFrameRate,
        ): Int {
            var result = NO_TICK
            lastFrameProcessedAtInMilliseconds = processedAtInMilliseconds
            if (lastFrameTime == -1L ||
                frameTimeInMilliseconds - lastFrameTime > MAXIMUM_FRAME_GAP_IN_MILLISECONDS + lastSleepInMilliseconds
            ) {
                lastFrameTime = frameTimeInMilliseconds
                lastProcessedFrameTime = frameTimeInMilliseconds
                phaseInMilliseconds = 0f
                displayFramesSinceTick = 0
                displayFrameInterval = 0f
                intervalMeasuredAtInMilliseconds = -1L
                unconfirmedInterval = 0
                result = RE_ANCHOR
            } else {
                val frameDelta = (frameTimeInMilliseconds - lastFrameTime).toInt()
                lastFrameTime = frameTimeInMilliseconds
                val previousInterval = unconfirmedInterval
                unconfirmedInterval = 0
                if (!hasSkippedDisplayFrames && frameDelta > 0) {
                    if (isConfirmingIntervals && hasLastFrameWorked) {
                        unconfirmedInterval = frameDelta
                    } else if (previousInterval in 1..frameDelta * 5 / 4) {
                        displayFrameInterval = previousInterval.toFloat()
                        intervalMeasuredAtInMilliseconds = frameTimeInMilliseconds - frameDelta
                    } else {
                        displayFrameInterval = frameDelta.toFloat()
                        intervalMeasuredAtInMilliseconds = frameTimeInMilliseconds
                    }
                }
                if (canTick) {
                    when (targetFrameRate) {
                        TargetFrameRate.DisplayDefault -> {
                            result = (frameTimeInMilliseconds - lastProcessedFrameTime).toInt()
                            lastProcessedFrameTime = frameTimeInMilliseconds
                        }

                        is TargetFrameRate.Limit -> {
                            phaseInMilliseconds += frameDelta
                            val interval = 1000f / targetFrameRate.framesPerSecond
                            val displayFrame = if (hasSkippedDisplayFrames) displayFrameInterval else frameDelta.toFloat()
                            if (phaseInMilliseconds >= interval - displayFrame / 2f) {
                                result = (frameTimeInMilliseconds - lastProcessedFrameTime).toInt()
                                lastProcessedFrameTime = frameTimeInMilliseconds
                                phaseInMilliseconds -= interval
                                if (phaseInMilliseconds >= interval) {
                                    phaseInMilliseconds = 0f
                                }
                            }
                        }

                        is TargetFrameRate.DisplayDivider -> {
                            displayFramesSinceTick += if (hasSkippedDisplayFrames) {
                                (frameDelta / displayFrameInterval).roundToInt().coerceAtLeast(1)
                            } else {
                                1
                            }
                            if (displayFramesSinceTick >= targetFrameRate.divisor) {
                                result = (frameTimeInMilliseconds - lastProcessedFrameTime).toInt()
                                lastProcessedFrameTime = frameTimeInMilliseconds
                                displayFramesSinceTick = 0
                            }
                        }
                    }
                } else {
                    lastProcessedFrameTime = frameTimeInMilliseconds
                    phaseInMilliseconds = 0f
                    displayFramesSinceTick = 0
                }
            }
            hasSkippedDisplayFrames = false
            lastSleepInMilliseconds = 0L
            hasLastFrameWorked = result != NO_TICK
            return result
        }

        fun sleepBeforeNextFrame(nowInMilliseconds: Long, targetFrameRate: TargetFrameRate): Long {
            if (lastFrameTime != -1L &&
                displayFrameInterval > 0f &&
                lastFrameTime - intervalMeasuredAtInMilliseconds < INTERVAL_REFRESH_PERIOD_IN_MILLISECONDS
            ) {
                val displayFramesUntilTick = when (targetFrameRate) {
                    TargetFrameRate.DisplayDefault -> 1
                    is TargetFrameRate.Limit -> ((1000f / targetFrameRate.framesPerSecond - phaseInMilliseconds) / displayFrameInterval).roundToInt()
                    is TargetFrameRate.DisplayDivider -> targetFrameRate.divisor - displayFramesSinceTick
                }
                if (displayFramesUntilTick >= 2) {
                    val sleepInMilliseconds = ((displayFramesUntilTick - 0.5f) * displayFrameInterval).toLong() -
                            (nowInMilliseconds - lastFrameProcessedAtInMilliseconds)
                    if (sleepInMilliseconds > 0L) {
                        return sleepInMilliseconds
                    }
                }
            }
            return 0L
        }

        fun onSlept(sleepInMilliseconds: Long) {
            hasSkippedDisplayFrames = true
            lastSleepInMilliseconds = sleepInMilliseconds
        }

        fun onResumed() {
            lastFrameTime = -1L
            phaseInMilliseconds = 0f
            displayFramesSinceTick = 0
            displayFrameInterval = 0f
            intervalMeasuredAtInMilliseconds = -1L
            unconfirmedInterval = 0
        }
    }

    private companion object {
        const val MAXIMUM_FRAME_GAP_IN_MILLISECONDS = 2_000L
        const val INTERVAL_REFRESH_PERIOD_IN_MILLISECONDS = 1_000L
        val TARGETS = listOf(1, 10, 30, 60, 125).map { TargetFrameRate.Limit(it) } +
                listOf(1, 2, 5, 300).map { TargetFrameRate.DisplayDivider(it) } +
                TargetFrameRate.DisplayDefault
    }
}
