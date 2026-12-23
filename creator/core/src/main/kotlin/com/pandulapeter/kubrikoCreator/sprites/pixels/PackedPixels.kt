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

/**
 * Pixels of one image, kept as numbers rather than objects, since a fill of a large image is millions of them. Each
 * [Pixel] is made only as it is asked for.
 */
public class PackedPixels private constructor(
    @PublishedApi internal val imageWidth: Int,
    @PublishedApi internal val indices: IntArray,
    @PublishedApi internal val colors: IntArray,
    override val size: Int,
) : AbstractList<Pixel>(),
    RandomAccess {

    override fun get(index: Int): Pixel {
        if (index !in 0 until size) throw IndexOutOfBoundsException("$index of $size pixels")
        return Pixel(indices[index] % imageWidth, indices[index] / imageWidth, colors[index])
    }

    /**
     * Calls [action] with where each pixel is and its color, making no [Pixel].
     */
    public inline fun forEachPixel(action: (x: Int, y: Int, color: Int) -> Unit) {
        for (index in 0 until size) action(indices[index] % imageWidth, indices[index] / imageWidth, colors[index])
    }

    /**
     * Sets every pixel in [pixels], those of an image as wide as the one these are of, or does nothing and returns false
     * for one of another width.
     */
    internal fun writeInto(pixels: IntArray, width: Int): Boolean {
        if (width != imageWidth) return false
        for (index in 0 until size) if (indices[index] < pixels.size) pixels[indices[index]] = colors[index]
        return true
    }

    /**
     * Gathers pixels inside [image], a later one of the same place winning.
     */
    public class Builder(
        private val image: PixelImage,
    ) {
        private var indices = IntArray(INITIAL_CAPACITY)
        private var colors = IntArray(INITIAL_CAPACITY)
        internal var size = 0
            private set

        /**
         * Adds the pixel at [x], [y] in [color] if it is inside the image.
         */
        public fun add(x: Int, y: Int, color: Int) {
            if (!image.contains(x, y)) return
            if (size == indices.size) {
                indices = indices.copyOf(size * 2)
                colors = colors.copyOf(size * 2)
            }
            indices[size] = y * image.width + x
            colors[size++] = color
        }

        /**
         * Adds the pixel at [x], [y] in [color] if it is inside the image and has another color there.
         */
        public fun addChange(x: Int, y: Int, color: Int) {
            if (image.contains(x, y) && image[x, y] != color) add(x, y, color)
        }

        /**
         * Where the pixel added as the [index]th is, counted row by row from the image's top left.
         */
        internal fun positionAt(index: Int): Int = indices[index]

        public fun build(): PackedPixels = PackedPixels(image.width, indices, colors, size)
    }

    private companion object {
        const val INITIAL_CAPACITY = 64
    }
}

/**
 * Calls [action] with where each pixel is and its color, making no [Pixel] when they are [PackedPixels].
 */
public inline fun List<Pixel>.forEachPixel(action: (x: Int, y: Int, color: Int) -> Unit) {
    if (this is PackedPixels) forEachPixel(action) else forEach { action(it.x, it.y, it.color) }
}
