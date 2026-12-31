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

import com.pandulapeter.kubriko.types.TargetFrameRate
import kotlin.math.floor
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/** Runs the viewport's frame loop on a panel whose frames are missed whenever the game's work takes longer than one of them. */
class FrameRatePacingTest {

    /**
     * The ticks per second the loop achieves. Every frame awaited draws for [drawTime], after [updateTime] if it ticks, and
     * the loop chooses its sleep between the two. Without [canSleep] it awaits every display frame.
     */
    private fun achievedRate(
        refreshRate: Double,
        target: TargetFrameRate,
        updateTime: Double,
        drawTime: Double,
        canSleep: Boolean = true,
    ): Double {
        val scheduler = FrameTickScheduler()
        val period = 1000.0 / refreshRate
        var frameTime = 0.0
        var ticks = 0
        while (frameTime < WARM_UP + DURATION) {
            val milliseconds = frameTime.toLong()
            val isTick = scheduler.onFrame(milliseconds, milliseconds, true, target) >= 0
            if (isTick && frameTime >= WARM_UP) ticks++
            val updatedAt = frameTime + if (isTick) updateTime else 0.0
            val sleep = if (canSleep) scheduler.sleepBeforeNextFrame(updatedAt.toLong(), target) else 0L
            if (sleep > 0L) scheduler.onSlept(sleep)
            val awaitedAt = maxOf(updatedAt + sleep, updatedAt + drawTime)
            frameTime = (floor(awaitedAt / period + 1e-6) + 1) * period
        }
        return ticks * 1000.0 / DURATION
    }

    @Test
    fun aDividerKeepsItsRateWhileATickTakesLongerThanOneDisplayFrame() {
        val failures = mutableListOf<String>()
        for (refreshRate in listOf(60.0, 120.0)) {
            for (divisor in 2..4) {
                for (share in listOf(0.5, 1.2, 1.5)) {
                    val work = share * 1000.0 / refreshRate
                    val target = TargetFrameRate.DisplayDivider(divisor)
                    val rate = achievedRate(refreshRate, target, updateTime = work / 2, drawTime = work / 2)
                    val awake = achievedRate(refreshRate, target, updateTime = work / 2, drawTime = work / 2, canSleep = false)
                    val line = "$refreshRate Hz / $divisor, $share frames of work: $rate, without sleeping $awake, documented ${refreshRate / divisor}"
                    if (rate < refreshRate / divisor * 0.9) failures += line
                }
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test
    fun aLimitNeverTicksLessForSleeping() = repeat(3_000) { seed ->
        val random = Random(seed)
        val refreshRate = REFRESH_RATES.random(random)
        val target = TargetFrameRate.Limit(random.nextInt(1, 241))
        val work = random.nextDouble(2.5) * 1000.0 / refreshRate
        val updateTime = work * random.nextDouble()
        val rate = achievedRate(refreshRate, target, updateTime, work - updateTime)
        val awake = achievedRate(refreshRate, target, updateTime, work - updateTime, canSleep = false)
        val name = "Seed $seed: $target at $refreshRate Hz, $updateTime + ${work - updateTime} ms of work"
        assertTrue(rate >= minOf(awake, target.framesPerSecond.toDouble()) * 0.93 - 0.5, "$name: $rate a second, $awake without sleeping")
        assertTrue(rate <= target.framesPerSecond * 1.02 + 0.5, "$name: $rate a second")
    }

    private companion object {
        const val WARM_UP = 2_000.0
        const val DURATION = 10_000.0
        val REFRESH_RATES = listOf(5.0, 24.0, 30.0, 48.0, 60.0, 80.0, 90.0, 120.0, 144.0, 240.0)
    }
}
