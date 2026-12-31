/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.shaders

import com.pandulapeter.kubriko.shaders.collection.RippleShader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RippleShaderTest {

    @Test
    fun theWavesMoveEvenlyHoweverLongTheyHaveBeenMoving() {
        val step = RippleShader.wavePhase(time = 16.0, speed = SPEED).toDouble()
        for (start in listOf(0.0, 300_000.0, 3_600_000.0)) {
            var previous = RippleShader.wavePhase(start, SPEED).toDouble()
            repeat(100) { index ->
                val phase = RippleShader.wavePhase(start + (index + 1) * 16, SPEED).toDouble()
                assertTrue(phase in 0.0..2 * PI + 1e-6)
                val advance = (phase - previous + 4 * PI).mod(2 * PI)
                assertEquals(0.0, minOf(abs(advance - step), 2 * PI - abs(advance - step)), 1e-3, "At ${start + index * 16} ms")
                previous = phase
            }
        }
    }

    private companion object {
        const val SPEED = 6.28f
    }
}
