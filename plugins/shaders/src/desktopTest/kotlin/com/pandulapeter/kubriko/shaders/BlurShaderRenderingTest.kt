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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import com.pandulapeter.kubriko.shaders.collection.BlurShader
import com.pandulapeter.kubriko.shaders.extensions.shader
import kotlin.test.Test
import kotlin.test.assertEquals

/** Blurs a white quarter on black, whose edges run through the middle of the image, and measures how wide they get. */
class BlurShaderRenderingTest {

    @Test
    fun theRadiusSpreadsAnEdgeAsFarAsItDoesOnAndroid() {
        val pixels = render(BlurShader.State(blurHorizontal = 20f, blurVertical = 20f))

        // Android's blur of a radius has a standard deviation of 0.57735 * radius + 0.5.
        assertEquals(12f, pixels.horizontalDeviation(), absoluteTolerance = 1.5f)
        assertEquals(12f, pixels.verticalDeviation(), absoluteTolerance = 1.5f)
    }

    @Test
    fun aBlurCanBeHorizontalOnly() {
        val pixels = render(BlurShader.State(blurHorizontal = 20f, blurVertical = 0f))

        assertEquals(12f, pixels.horizontalDeviation(), absoluteTolerance = 1.5f)
        assertEquals(0f, pixels.verticalDeviation())
    }

    @Test
    fun aBlurCanBeVerticalOnly() {
        val pixels = render(BlurShader.State(blurHorizontal = 0f, blurVertical = 20f))

        assertEquals(0f, pixels.horizontalDeviation())
        assertEquals(12f, pixels.verticalDeviation(), absoluteTolerance = 1.5f)
    }

    @Test
    fun aBlurWithoutARadiusLeavesTheContentAsItIs() {
        for (radius in listOf(0f, -5f)) {
            val pixels = render(BlurShader.State(blurHorizontal = radius, blurVertical = radius))

            assertEquals(0f, pixels.horizontalDeviation())
            assertEquals(0f, pixels.verticalDeviation())
        }
    }

    private fun render(state: BlurShader.State): PixelMap {
        val scene = ImageComposeScene(width = SIZE, height = SIZE) {
            Canvas(Modifier.fillMaxSize().shader(BlurShader(state), mutableLongStateOf(0L))) {
                drawRect(Color.Black)
                drawRect(Color.White, topLeft = Offset(center.x, 0f), size = Size(size.width / 2, size.height / 2))
            }
        }
        return try {
            scene.render().use { it.toComposeImageBitmap().toPixelMap() }
        } finally {
            scene.close()
        }
    }

    private fun PixelMap.horizontalDeviation() = deviation { this[it, 5].red }

    private fun PixelMap.verticalDeviation() = deviation { this[SIZE - 5, it].red }

    /** A blurred edge takes two standard deviations to get from 16% to 84% of its brightness. */
    private fun deviation(brightness: (Int) -> Float) = (0 until SIZE).count { brightness(it) in 0.16f..0.84f } / 2f

    private companion object {
        const val SIZE = 200
    }
}
