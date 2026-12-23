/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sprites.pixels

import com.sun.management.ThreadMXBean
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PixelShapesTest {
    private val blank = image(".....", ".....", ".....", ".....", ".....")

    private fun drawn(points: List<Pair<Int, Int>>) = blank.with(points.map { (x, y) -> Pixel(x, y, colorOf('a')) }).rows()

    private fun changed(pixels: List<Pixel>) = blank.with(pixels).rows()

    private val a = colorOf('a')

    @Test
    fun aLineCoversOnePixelPerStepBothEndsIncluded() {
        assertEquals(listOf("a....", ".a...", "..a..", "...a.", "....a"), drawn(PixelShapes.line(0, 0, 4, 4)))
        assertEquals(listOf(".....", ".....", "aaaaa", ".....", "....."), drawn(PixelShapes.line(4, 2, 0, 2)))
        assertEquals(listOf(0 to 0), PixelShapes.line(0, 0, 0, 0))
    }

    @Test
    fun aRectangleIsItsOutlineOrAllOfItWhicheverCornersComeFirst() {
        assertEquals(listOf(".....", ".aaa.", ".a.a.", ".aaa.", "....."), changed(PixelShapes.rectangle(blank, a, 3, 3, 1, 1, isFilled = false)))
        assertEquals(listOf(".....", ".aaa.", ".aaa.", ".aaa.", "....."), changed(PixelShapes.rectangle(blank, a, 1, 1, 3, 3, isFilled = true)))
    }

    @Test
    fun anEllipseFillsItsRectangleRoundly() {
        assertEquals(listOf(".aaa.", "aaaaa", "aaaaa", "aaaaa", ".aaa."), changed(PixelShapes.ellipse(blank, a, 0, 0, 4, 4, isFilled = true)))
        assertEquals(listOf(".aaa.", "a...a", "a...a", "a...a", ".aaa."), changed(PixelShapes.ellipse(blank, a, 4, 4, 0, 0, isFilled = false)))
        assertEquals(listOf(".....", ".....", "aaaaa", ".....", "....."), changed(PixelShapes.ellipse(blank, a, 0, 2, 4, 2, isFilled = false)))
    }

    @Test
    fun aFloodFillReachesOnlyTheTouchingPixelsOfItsColorUnlessToldOtherwise() {
        val image = image("aab", "bab", "baa")
        assertEquals(listOf("ccb", "bcb", "bcc"), image.with(PixelShapes.floodFill(image, colorOf('c'), 0, 0)).rows())
        assertEquals(listOf("aac", "bac", "baa"), image.with(PixelShapes.floodFill(image, colorOf('c'), 2, 0)).rows())
        assertEquals(listOf("aac", "cac", "caa"), image.with(PixelShapes.floodFill(image, colorOf('c'), 2, 0, isContiguous = false)).rows())
        assertEquals(emptyList(), PixelShapes.floodFill(image, colorOf('c'), 3, 0))
    }

    @Test
    fun aFillTakesEverySeeThroughPixelForTheSameColorWhateverItHolds() {
        val image = PixelImage(4, 1, intArrayOf(PixelImage.TRANSPARENT, 0x00FFFFFF, a, 0x00123456))
        val b = colorOf('b')
        assertEquals(listOf(b, b, a, 0x00123456), image.with(PixelShapes.floodFill(image, b, 0, 0)).toIntArray().toList(), "it still stops at another color")
        assertEquals(listOf("bbab"), image.with(PixelShapes.floodFill(image, b, 1, 0, isContiguous = false)).rows())
        assertEquals(emptyList(), PixelShapes.floodFill(image, PixelImage.TRANSPARENT, 1, 0), "already see-through")
    }

    @Test
    fun onlyPixelsInsideTheImageWhoseColorChangesAreCovered() {
        val image = image("ab", "bb")
        assertEquals(listOf(Pixel(1, 0, a), Pixel(0, 1, a), Pixel(1, 1, a)), PixelShapes.rectangle(image, a, -5, -5, 5, 5, isFilled = true))
        assertEquals(emptyList(), PixelShapes.floodFill(image, a, 0, 0))
        assertEquals(emptyList(), PixelShapes.rectangle(image, a, 7, 7, 9, 9, isFilled = true))
    }

    @Test
    fun pixelsOfOneImageAreDrawnOnOneOfAnotherSizeWhereTheyWere() {
        val pixels = PixelShapes.rectangle(image("..", ".."), a, 1, 0, 1, 1, isFilled = true)
        assertEquals(listOf(".a.", ".a."), image("...", "...").with(pixels).rows())
        assertEquals(listOf(".a"), image("..").with(pixels).rows())
    }

    @Test
    fun fillingALargeImageTakesMemoryOfItsOwnSizeRatherThanAnObjectPerPixel() {
        val size = 2048
        val image = PixelImage(size, size)
        val threads = ManagementFactory.getThreadMXBean() as ThreadMXBean
        val before = threads.currentThreadAllocatedBytes
        val filled = PixelShapes.floodFill(image, a, size / 2, size / 2)
        val bytesPerPixel = (threads.currentThreadAllocatedBytes - before).toDouble() / (size * size)
        assertEquals(size * size, filled.size)
        assertTrue(bytesPerPixel < 40, "Filling took $bytesPerPixel bytes for each pixel.")
        assertEquals(PixelImage(size, size, IntArray(size * size) { a }), image.with(filled))
    }

    @Test
    fun goingThroughAFilledImageMakesNoObjectPerPixel() {
        val size = 1024
        val filled: List<Pixel> = PixelShapes.floodFill(PixelImage(size, size), a, 0, 0)
        val threads = ManagementFactory.getThreadMXBean() as ThreadMXBean
        var sum = 0L
        val before = threads.currentThreadAllocatedBytes
        filled.forEachPixel { x, y, color -> if (color == a) sum += x + y }
        val bytes = threads.currentThreadAllocatedBytes - before
        assertEquals(size.toLong() * size * (size - 1), sum)
        assertTrue(bytes < size * size, "Going through $size x $size pixels took $bytes bytes.")
    }

    @Test
    fun thePixelsOfAnyListAreGoneThroughInTheirOrder() {
        val pixels = listOf(Pixel(2, 0, a), Pixel(1, 3, colorOf('b')))
        listOf(pixels, PackedPixels.Builder(blank).apply { pixels.forEach { add(it.x, it.y, it.color) } }.build()).forEach { list ->
            val seen = mutableListOf<Pixel>()
            list.forEachPixel { x, y, color -> seen += Pixel(x, y, color) }
            assertEquals(pixels, seen)
        }
    }
}
