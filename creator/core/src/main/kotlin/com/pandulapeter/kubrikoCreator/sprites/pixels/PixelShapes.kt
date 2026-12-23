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
import kotlin.math.min

/**
 * The pixels the sprite editor's tools cover: a line's as points (`x` to `y`), and those of what covers an area as the
 * changes it makes to an image ([PackedPixels]), so that the tools and the AI's drawing share one path ([PixelImage.with]).
 */
public object PixelShapes {

    /**
     * The pixels of a line from [x0], [y0] to [x1], [y1], both ends included, one per step along its longer side.
     */
    public fun line(x0: Int, y0: Int, x1: Int, y1: Int): List<Pair<Int, Int>> {
        val points = ArrayList<Pair<Int, Int>>()
        val dx = abs(x1 - x0)
        val dy = -abs(y1 - y0)
        val stepX = if (x0 < x1) 1 else -1
        val stepY = if (y0 < y1) 1 else -1
        var x = x0
        var y = y0
        var error = dx + dy
        while (true) {
            points += x to y
            if (x == x1 && y == y1) return points
            val doubled = 2 * error
            if (doubled >= dy) {
                error += dy
                x += stepX
            }
            if (doubled <= dx) {
                error += dx
                y += stepY
            }
        }
    }

    /**
     * The pixels of [image] that the rectangle with the corners [x0], [y0] and [x1], [y1] (in any order), its outline or
     * all of it, turns to [color].
     */
    public fun rectangle(image: PixelImage, color: Int, x0: Int, y0: Int, x1: Int, y1: Int, isFilled: Boolean): List<Pixel> {
        val left = min(x0, x1)
        val right = max(x0, x1)
        val top = min(y0, y1)
        val bottom = max(y0, y1)
        val pixels = PackedPixels.Builder(image)
        forEachInside(image, left, top, right, bottom) { x, y ->
            if (isFilled || x == left || x == right || y == top || y == bottom) pixels.addChange(x, y, color)
        }
        return pixels.build()
    }

    /**
     * The pixels of [image] that the ellipse inside the rectangle with the corners [x0], [y0] and [x1], [y1] (in any
     * order), its outline or all of it, turns to [color]: a pixel is inside when its middle is, and on the outline when one
     * of its four neighbours isn't.
     */
    public fun ellipse(image: PixelImage, color: Int, x0: Int, y0: Int, x1: Int, y1: Int, isFilled: Boolean): List<Pixel> {
        val left = min(x0, x1)
        val right = max(x0, x1)
        val top = min(y0, y1)
        val bottom = max(y0, y1)
        val centerX = (left + right) / 2.0
        val centerY = (top + bottom) / 2.0
        val radiusX = (right - left + 1) / 2.0
        val radiusY = (bottom - top + 1) / 2.0
        fun isInside(x: Int, y: Int): Boolean {
            if (x !in left..right || y !in top..bottom) return false
            val normalizedX = (x - centerX) / radiusX
            val normalizedY = (y - centerY) / radiusY
            return normalizedX * normalizedX + normalizedY * normalizedY <= 1.0
        }
        val pixels = PackedPixels.Builder(image)
        forEachInside(image, left, top, right, bottom) { x, y ->
            if (isInside(x, y) && (isFilled || !isInside(x - 1, y) || !isInside(x + 1, y) || !isInside(x, y - 1) || !isInside(x, y + 1))) {
                pixels.addChange(x, y, color)
            }
        }
        return pixels.build()
    }

    /**
     * The pixels a flood fill from [x], [y] of [image] turns to [color]: those of the color there that touch it through
     * others of that color (side by side, not corner to corner), or every pixel of that color when it isn't
     * [isContiguous]. None when it starts outside the image, or on that color already. Every see-through pixel is of one
     * color, whatever it holds: other programs leave all sorts of values in them, which no one can see.
     */
    public fun floodFill(image: PixelImage, color: Int, x: Int, y: Int, isContiguous: Boolean = true): List<Pixel> {
        if (!image.contains(x, y)) return emptyList()
        val target = image[x, y]
        if (looksSame(target, color)) return emptyList()
        val pixels = PackedPixels.Builder(image)
        if (!isContiguous) {
            forEachInside(image, 0, 0, image.width - 1, image.height - 1) { pixelX, pixelY -> if (looksSame(image[pixelX, pixelY], target)) pixels.add(pixelX, pixelY, color) }
            return pixels.build()
        }
        val isVisited = BooleanArray(image.width * image.height)
        fun visit(pixelX: Int, pixelY: Int) {
            if (!image.contains(pixelX, pixelY) || !looksSame(image[pixelX, pixelY], target)) return
            val position = pixelY * image.width + pixelX
            if (isVisited[position]) return
            isVisited[position] = true
            pixels.add(pixelX, pixelY, color)
        }
        visit(x, y)
        // What was filled is also the queue of the pixels whose neighbours are still to be looked at.
        var next = 0
        while (next < pixels.size) {
            val position = pixels.positionAt(next++)
            val pixelX = position % image.width
            val pixelY = position / image.width
            visit(pixelX - 1, pixelY)
            visit(pixelX + 1, pixelY)
            visit(pixelX, pixelY - 1)
            visit(pixelX, pixelY + 1)
        }
        return pixels.build()
    }

    private fun looksSame(color: Int, other: Int) = color == other || (color ushr 24 == 0 && other ushr 24 == 0)

    /**
     * Calls [action] with each pixel from [left], [top] to [right], [bottom], both included, that is inside [image].
     */
    private inline fun forEachInside(image: PixelImage, left: Int, top: Int, right: Int, bottom: Int, action: (x: Int, y: Int) -> Unit) {
        for (y in max(top, 0)..min(bottom, image.height - 1)) {
            for (x in max(left, 0)..min(right, image.width - 1)) action(x, y)
        }
    }
}
