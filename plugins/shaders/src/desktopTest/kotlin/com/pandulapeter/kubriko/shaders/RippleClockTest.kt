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

import androidx.compose.ui.graphics.ImageBitmap
import com.pandulapeter.kubriko.shaders.collection.RippleShader
import com.pandulapeter.kubriko.shaders.extensions.ShaderUniformProvider
import kotlin.math.PI
import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The ripple's waves over a day of play. */
class RippleClockTest {

    @Test
    fun itsWavesAreWhereTheyShouldBeForADay() = assertWavesKeepTime(speed = RippleShader.State().speed)

    @Test
    fun wavesOfAnotherSpeedAreWhereTheyShouldBeForADay() = assertWavesKeepTime(speed = 0.0123f)

    private fun assertWavesKeepTime(speed: Float) {
        val shader = RippleShader(RippleShader.State(speed = speed))
        var milliseconds = 0L
        var frame = 0L
        val largestErrors = List(24) {
            val start = milliseconds
            var largestError = 0.0
            while (milliseconds - start < 3_600_000L) {
                val now = ++frame * 1_000L / 144L
                shader.update((now - milliseconds).toInt())
                milliseconds = now
                val distance = (shader.phase() - milliseconds.toDouble() * speed).mod(2 * PI)
                largestError = maxOf(largestError, minOf(distance, 2 * PI - distance))
            }
            largestError
        }
        assertTrue(largestErrors.all { it < 0.001 }, "Radians the waves are off in every hour, at 144 Hz: $largestErrors")
    }

    @Test
    fun aMillisecondMakesAnotherStateEvenAfterADay() {
        val shader = RippleShader(RippleShader.State(time = 86_400_000f))
        val before = shader.shaderState

        shader.update(1)

        assertNotEquals(before, shader.shaderState)
    }

    private fun RippleShader.phase(): Double {
        var phase = Double.NaN
        val uniforms = object : ShaderUniformProvider {
            override fun uniform(name: String, value: Int) = Unit

            override fun uniform(name: String, value: Float) {
                phase = value.toDouble()
            }

            override fun uniform(name: String, value1: Float, value2: Float) = Unit

            override fun uniform(name: String, value: ImageBitmap) = Unit
        }
        with(shaderState) { uniforms.applyUniforms() }
        return phase
    }
}
