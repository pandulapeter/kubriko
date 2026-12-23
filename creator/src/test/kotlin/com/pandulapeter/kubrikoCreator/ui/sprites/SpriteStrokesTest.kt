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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import com.pandulapeter.kubrikoCreator.sprites.pixels.Pixel
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelImage
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelShapes
import com.pandulapeter.kubrikoCreator.ui.components.CHECKERBOARD_LIGHT
import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpriteStrokesTest {
    private val blue = 0xFF0000FF.toInt()

    @Test
    fun theOverlayCoversOnlyTheShapesBounds() {
        val overlay = overlayOf(listOf(Pixel(900, 40, blue), Pixel(898, 41, blue)))!!
        assertEquals(898 to 40, overlay.left to overlay.top)
        assertEquals(3 to 2, overlay.bitmap.width to overlay.bitmap.height)
        val pixels = overlay.bitmap.toPixelMap()
        assertEquals(Color(blue), pixels[2, 0])
        assertEquals(Color(blue), pixels[0, 1])
        assertEquals(0f, pixels[0, 0].alpha, "what the shape doesn't cover shows the frame")
        assertNull(overlayOf(emptyList()))
    }

    @Test
    fun anErasedPixelShowsAsTheCheckerboardsLightGray() {
        val overlay = overlayOf(listOf(Pixel(5, 6, PixelImage.TRANSPARENT), Pixel(6, 6, 0x80FF0000.toInt())))!!
        val pixels = overlay.bitmap.toPixelMap()
        assertEquals(CHECKERBOARD_LIGHT, pixels[0, 0])
        assertEquals(Color(0x80FF0000), pixels[1, 0])
    }

    @Test
    fun theOverlayOfALargeShapeTakesNoObjectPerPixel() {
        val size = 1024
        val filled = PixelShapes.floodFill(PixelImage(size, size), blue, 0, 0)
        val threads = ManagementFactory.getThreadMXBean() as ThreadMXBean
        val before = threads.currentThreadAllocatedBytes
        val overlay = overlayOf(filled)!!
        val bytesPerPixel = (threads.currentThreadAllocatedBytes - before).toDouble() / (size * size)
        assertEquals(size to size, overlay.bitmap.width to overlay.bitmap.height)
        assertTrue(bytesPerPixel < 12, "The overlay took $bytesPerPixel bytes for each pixel.")
    }
}
