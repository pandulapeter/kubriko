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

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class TimerFrameRateTest {

    @Test
    fun aTimerFiresOnScheduleAtAnyFrameRate() = repeat(2_000) { seed ->
        val random = Random(seed)
        val period = random.nextLong(1, 1_500)
        val longestFrame = listOf(5, 17, 210, 2_000).random(random)
        var repeated = 0
        var once = 0
        val repeating = Timer(period, shouldTriggerMultipleTimes = true) { repeated++ }
        val oneShot = Timer(period) { once++ }
        var time = 0L
        var deadlinesMet = 0
        repeat(500) {
            val delta = random.nextInt(longestFrame + 1)
            val before = time / period
            time += delta
            if (time / period > before) deadlinesMet++
            repeating.update(delta)
            oneShot.update(delta)
            assertEquals(deadlinesMet, repeated, "Seed $seed at $time ms: a repeating timer of $period ms")
            assertEquals(if (time >= period) 1 else 0, once, "Seed $seed at $time ms: a single timer of $period ms")
        }
    }
}
