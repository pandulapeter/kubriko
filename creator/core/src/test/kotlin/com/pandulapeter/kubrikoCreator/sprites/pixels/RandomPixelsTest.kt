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

import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The pixel operations on random small images, down to a single pixel, with shapes reaching past their edges, held
 * against the simplest way to say what each should do, or against what must hold whatever the image.
 */
class RandomPixelsTest {
    private val hidden = 0x00FF0000
    private val palette = listOf(PixelImage.TRANSPARENT, hidden, colorOf('a'), colorOf('b'), 0x80FF0000.toInt())

    private fun Random.randomImage(largestSide: Int = 6): PixelImage {
        val width = nextInt(1, largestSide + 1)
        val height = nextInt(1, largestSide + 1)
        return PixelImage(width, height, IntArray(width * height) { palette.random(this) })
    }

    private fun Random.coordinate() = nextInt(-MARGIN, 6 + MARGIN)

    private fun eachCase(count: Int = 500, check: Random.(case: String) -> Unit) = repeat(count) { seed -> Random(seed).check("seed $seed") }

    private fun PixelImage.points() = (0 until height).flatMap { y -> (0 until width).map { x -> x to y } }

    private fun isSeeThrough(color: Int) = color ushr 24 == 0

    @Test
    fun aLineGoesFromOneEndToTheOtherInTouchingPixelsNeverMoreThanHalfAPixelAway() = eachCase { case ->
        val (x0, y0, x1, y1) = List(4) { nextInt(-40, 40) }
        val points = PixelShapes.line(x0, y0, x1, y1)
        val steps = max(abs(x1 - x0), abs(y1 - y0))
        assertEquals(steps + 1, points.size, case)
        assertEquals(x0 to y0, points.first(), case)
        assertEquals(x1 to y1, points.last(), case)
        points.zipWithNext { (x, y), (nextX, nextY) -> assertEquals(1, max(abs(nextX - x), abs(nextY - y)), case) }
        points.forEachIndexed { index, (x, y) ->
            val progress = if (steps == 0) 0.0 else index.toDouble() / steps
            assertTrue(abs(x0 + (x1 - x0) * progress - x) <= 0.5001 && abs(y0 + (y1 - y0) * progress - y) <= 0.5001, "$case: $x, $y is off the line")
        }
    }

    @Test
    fun aShapeReachingPastTheImageIsCutAtItsEdgesAndListsOnlyThePixelsItChanges() = eachCase { case ->
        val image = randomImage()
        val color = palette.random(this)
        val (x0, y0, x1, y1) = List(4) { coordinate() }
        val isFilled = nextBoolean()
        val around = PixelImage(image.width + 2 * ROOM, image.height + 2 * ROOM).withPasted(image, ROOM, ROOM)
        val shapes = listOf<(PixelImage, Int) -> List<Pixel>>(
            { target, moved -> PixelShapes.rectangle(target, color, x0 + moved, y0 + moved, x1 + moved, y1 + moved, isFilled) },
            { target, moved -> PixelShapes.ellipse(target, color, x0 + moved, y0 + moved, x1 + moved, y1 + moved, isFilled) },
        )
        shapes.forEach { shape ->
            val pixels = shape(image, 0)
            assertEquals(around.with(shape(around, ROOM)).cropped(ROOM, ROOM, image.width, image.height), image.with(pixels), case)
            assertTrue(pixels.all { it.color == color && image.contains(it.x, it.y) && image[it.x, it.y] != color }, case)
            assertEquals(pixels.size, pixels.distinct().size, case)
        }
    }

    @Test
    fun aFilledRectangleIsEveryPixelBetweenItsCornersAndAnOutlineTheOnesAtItsSides() = eachCase { case ->
        val image = randomImage()
        val (x0, y0, x1, y1) = List(4) { coordinate() }
        val color = colorOf('z')
        val inside = image.points().filter { (x, y) -> (x - x0) * (x - x1) <= 0 && (y - y0) * (y - y1) <= 0 }
        val sides = inside.filter { (x, y) -> x == x0 || x == x1 || y == y0 || y == y1 }
        assertEquals(inside.toSet(), PixelShapes.rectangle(image, color, x0, y0, x1, y1, isFilled = true).map { it.x to it.y }.toSet(), case)
        assertEquals(sides.toSet(), PixelShapes.rectangle(image, color, x0, y0, x1, y1, isFilled = false).map { it.x to it.y }.toSet(), case)
    }

    @Test
    fun anEllipseIsTheSameFromEverySideAndItsOutlineClosesItsFill() = eachCase(count = 150) { case ->
        val width = nextInt(1, 16)
        val height = nextInt(1, 16)
        val color = colorOf('a')
        fun drawn(width: Int, height: Int, isFilled: Boolean, isFromTheOtherCorner: Boolean = false) = PixelImage(width, height).let { blank ->
            val (left, right) = if (isFromTheOtherCorner) width - 1 to 0 else 0 to width - 1
            blank.with(PixelShapes.ellipse(blank, color, left, 0, right, height - 1, isFilled))
        }
        listOf(true, false).forEach { isFilled ->
            val ellipse = drawn(width, height, isFilled)
            assertEquals(ellipse, PixelOperations.flippedHorizontally(ellipse), case)
            assertEquals(ellipse, PixelOperations.flippedVertically(ellipse), case)
            assertEquals(drawn(height, width, isFilled), PixelOperations.rotated(ellipse, isClockwise = true), case)
            assertEquals(ellipse, drawn(width, height, isFilled, isFromTheOtherCorner = true), case)
        }
        val filled = drawn(width, height, isFilled = true)
        fun isCovered(x: Int, y: Int) = filled.contains(x, y) && filled[x, y] == color
        val edge = filled.points().filter { (x, y) -> isCovered(x, y) && !(isCovered(x - 1, y) && isCovered(x + 1, y) && isCovered(x, y - 1) && isCovered(x, y + 1)) }
        assertTrue(edge.isNotEmpty(), case)
        val outline = drawn(width, height, isFilled = false)
        assertEquals(edge, outline.points().filter { (x, y) -> outline[x, y] == color }, case)
    }

    @Test
    fun aFillReachesWhatSpreadingFromPixelToPixelReaches() = eachCase { case ->
        val image = randomImage()
        val x = nextInt(-1, image.width + 1)
        val y = nextInt(-1, image.height + 1)
        val color = palette.random(this)
        fun looksSame(one: Int, other: Int) = one == other || (isSeeThrough(one) && isSeeThrough(other))
        fun reached(isContiguous: Boolean): Set<Pair<Int, Int>> {
            if (!image.contains(x, y) || looksSame(image[x, y], color)) return emptySet()
            val alike = image.points().filter { (otherX, otherY) -> looksSame(image[otherX, otherY], image[x, y]) }
            if (!isContiguous) return alike.toSet()
            var reached = setOf(x to y)
            while (true) {
                val next = alike.filter { (otherX, otherY) -> reached.any { (reachedX, reachedY) -> abs(otherX - reachedX) + abs(otherY - reachedY) <= 1 } }.toSet()
                if (next == reached) return reached
                reached = next
            }
        }
        listOf(true, false).forEach { isContiguous ->
            val filled = PixelShapes.floodFill(image, color, x, y, isContiguous)
            assertEquals(reached(isContiguous), filled.map { it.x to it.y }.toSet(), "$case, contiguous: $isContiguous")
            assertEquals(filled.size, filled.distinct().size, case)
            assertTrue(filled.all { it.color == color }, case)
        }
    }

    @Test
    fun packedPixelsAreDrawnAsAListOfThemIsOnAnImageOfAnySizeALaterOneWinning() = eachCase { case ->
        val image = randomImage()
        val pixels = List(nextInt(100)) { Pixel(coordinate(), coordinate(), palette.random(this)) }
        val packed = PackedPixels.Builder(image).apply { pixels.forEach { add(it.x, it.y, it.color) } }.build()
        val inside = pixels.filter { image.contains(it.x, it.y) }
        assertEquals(inside, packed.toList(), case)
        listOf(image, randomImage(), PixelImage(image.width, nextInt(1, 7))).forEach { target ->
            val expected = target.points().map { (x, y) -> inside.lastOrNull { it.x == x && it.y == y }?.color ?: target[x, y] }
            assertEquals(expected, target.with(packed).toIntArray().toList(), case)
            assertEquals(expected, target.with(inside).toIntArray().toList(), case)
        }
    }

    @Test
    fun aPieceCutOutAndPutBackLeavesTheImageAsItWasHoweverFarItReachesPastIt() = eachCase { case ->
        val image = randomImage()
        val piece = randomImage()
        val left = coordinate()
        val top = coordinate()
        val pasted = image.withPasted(piece, left, top)
        image.points().forEach { (x, y) ->
            assertEquals(if (piece.contains(x - left, y - top)) piece[x - left, y - top] else image[x, y], pasted[x, y], "$case: $x, $y")
        }
        assertEquals(image, pasted.withPasted(image.cropped(left, top, piece.width, piece.height), left, top), case)
    }

    @Test
    fun turningFlippingShiftingAndGrowingAnImageCanAllBeTakenBack() = eachCase { case ->
        val image = randomImage()
        val isClockwise = nextBoolean()
        val dx = nextInt(-20, 20)
        val dy = nextInt(-20, 20)
        assertEquals(image, PixelOperations.flippedHorizontally(PixelOperations.flippedHorizontally(image)), case)
        assertEquals(image, PixelOperations.flippedVertically(PixelOperations.flippedVertically(image)), case)
        assertEquals(image, PixelOperations.rotated(PixelOperations.rotated(image, isClockwise), !isClockwise), case)
        assertEquals(image, (1..4).fold(image) { turned, _ -> PixelOperations.rotated(turned, isClockwise) }, case)
        assertEquals(image, PixelOperations.shifted(PixelOperations.shifted(image, dx, dy), -dx, -dy), case)
        assertEquals(image, PixelOperations.shifted(image, image.width * dx, image.height * dy), case)
        CanvasAnchor.entries.forEach { anchor ->
            val grown = PixelOperations.resizedCanvas(image, image.width + nextInt(5), image.height + nextInt(5), anchor)
            assertEquals(image, PixelOperations.resizedCanvas(grown, image.width, image.height, anchor), "$case, $anchor")
        }
    }

    private companion object {
        /**
         * How far past the image shapes reach.
         */
        const val MARGIN = 5

        /**
         * Enough space around the image for the whole of every shape.
         */
        const val ROOM = 12
    }
}
