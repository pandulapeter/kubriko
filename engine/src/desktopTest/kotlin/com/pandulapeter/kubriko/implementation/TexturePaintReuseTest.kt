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

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.registerSkiaGraphics
import kotlin.test.Test
import kotlin.test.assertTrue

/** Holds drawing many textures in turn to reusing the paints built for them. */
class TexturePaintReuseTest {
    init {
        registerSkiaGraphics()
    }

    private val canvas = Canvas(ImageBitmap(8, 8))
    private val positions = floatArrayOf(0f, 0f, 8f, 0f, 0f, 8f)
    private val colors = IntArray(3) { -1 }
    private val indices = shortArrayOf(0, 1, 2)

    private fun measureBytesPerDraw(textureCount: Int): Double {
        val textures = List(textureCount) { ImageBitmap(64, 64) }
        return measureAllocatedBytesPerRun {
            textures.forEach { texture ->
                drawTriangles(canvas, positions, colors, indices, vertexCount = 3, indexCount = 3, texCoords = positions, texture = texture)
            }
        } / textureCount
    }

    @Test
    fun `a draw allocates the same however many textures take turns`() {
        val few = measureBytesPerDraw(textureCount = 2)
        val many = measureBytesPerDraw(textureCount = 32)

        assertTrue(many <= few + 32, "$many B per draw with 32 textures, $few B with 2")
    }
}
