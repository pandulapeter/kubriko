/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.sprites

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SpriteCanvasDrawingTest {
    private val light = Color(0xFFCCCCCC)
    private val dark = Color(0xFF999999)

    /**
     * Counts the rectangles drawn on [canvas].
     */
    private class RectangleCounter(private val canvas: Canvas) : Canvas by canvas {
        var count = 0
            private set

        override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) {
            count++
            canvas.drawRect(left, top, right, bottom, paint)
        }
    }

    @Test
    fun aHugeCheckerboardIsAFewDrawsWithItsSquaresStartingAtItsCorner() = uiTest {
        val image = ImageBitmap(64, 64)
        val canvas = RectangleCounter(Canvas(image))
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(64f, 64f)) {
            drawCheckerboard(Rect(-8_003f, 5f, 24_765f, 32_773f))
        }
        assertTrue(canvas.count <= 2, "${canvas.count} rectangles")
        val pixels = image.toPixelMap()
        assertEquals(0f, pixels[0, 4].alpha)
        assertEquals(listOf(light, light, dark, dark), listOf(pixels[0, 5], pixels[4, 5], pixels[5, 5], pixels[12, 5]))
        assertEquals(listOf(dark, light), listOf(pixels[0, 13], pixels[5, 13]))
    }

    @Test
    fun onlyThePixelsOnTheCanvasAreShown() {
        fun shown(pan: Offset) = SpriteCanvasGeometry(Size(100f, 60f), 1_000, 1_000, zoom = 10, pan).shownPixels
        assertEquals(IntRect(495, 497, 506, 504), shown(Offset.Zero))
        assertEquals(IntRect(0, 0, 6, 4), shown(Offset(5_000f, 5_000f)))
        assertTrue(shown(Offset(90_000f, 0f)).isEmpty)
        assertEquals(IntRect(0, 0, 4, 2), SpriteCanvasGeometry(Size(100f, 60f), 4, 2, zoom = 10, Offset.Zero).shownPixels)
    }
}
