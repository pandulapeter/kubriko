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

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import com.pandulapeter.kubrikoCreator.sprites.pixels.PackedPixels
import com.pandulapeter.kubrikoCreator.sprites.pixels.Pixel
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelImage
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelShapes
import com.pandulapeter.kubrikoCreator.sprites.pixels.forEachPixel

/**
 * The pixels a stroke of [tool] through [points] (the pixels the pointer passed, in order) turns to [color] on [frame]:
 * only those inside it whose color changes, so a stroke that changes nothing makes no step.
 *
 * @param isFilled Whether a rectangle or an ellipse is filled rather than outlined.
 * @param isContiguous Whether a fill reaches only the pixels touching the first one.
 */
internal fun strokePixels(
    tool: SpriteTool,
    points: List<IntOffset>,
    frame: PixelImage,
    color: Int,
    isFilled: Boolean = false,
    isContiguous: Boolean = true,
): List<Pixel> {
    val first = points.firstOrNull() ?: return emptyList()
    val last = points.last()
    return when (tool) {
        SpriteTool.PENCIL -> linePixels(points, frame, color)
        SpriteTool.ERASER -> linePixels(points, frame, PixelImage.TRANSPARENT)
        SpriteTool.LINE -> linePixels(listOf(first, last), frame, color)
        SpriteTool.RECTANGLE -> PixelShapes.rectangle(frame, color, first.x, first.y, last.x, last.y, isFilled)
        SpriteTool.ELLIPSE -> PixelShapes.ellipse(frame, color, first.x, first.y, last.x, last.y, isFilled)
        SpriteTool.FILL -> PixelShapes.floodFill(frame, color, first.x, first.y, isContiguous)
        SpriteTool.PICKER, SpriteTool.SELECT -> emptyList()
    }
}

private fun linePixels(points: List<IntOffset>, frame: PixelImage, color: Int): List<Pixel> {
    val covered = listOf(points.first().x to points.first().y) + points.zipWithNext { from, to -> PixelShapes.line(from.x, from.y, to.x, to.y) }.flatten()
    return covered.distinct().filter { (x, y) -> frame.contains(x, y) && frame[x, y] != color }.map { (x, y) -> Pixel(x, y, color) }
}

/**
 * The selection of [frame] dragged from [from] to [to] (pixels, in any order), both included, cut to the frame, or null
 * when it covers none of it.
 */
internal fun selectionOf(from: IntOffset, to: IntOffset, frame: PixelImage): IntRect? {
    val left = minOf(from.x, to.x).coerceAtLeast(0)
    val top = minOf(from.y, to.y).coerceAtLeast(0)
    val right = (maxOf(from.x, to.x) + 1).coerceAtMost(frame.width)
    val bottom = (maxOf(from.y, to.y) + 1).coerceAtMost(frame.height)
    return if (left < right && top < bottom) IntRect(left, top, right, bottom) else null
}

/**
 * Pixels lifted off a frame (or pasted) that follow the pointer until they are put down: [image] with its top left at
 * [position], and where it was lifted from ([liftedFrom]), which is cleared when it is put down, or null for pasted ones.
 */
internal data class FloatingPixels(
    val image: PixelImage,
    val position: IntOffset,
    val liftedFrom: IntRect? = null,
) {
    val bounds: IntRect get() = IntRect(position.x, position.y, position.x + image.width, position.y + image.height)

    /**
     * The pixels putting these down on [frame] draws: what they were lifted from turned see-through, then each of them,
     * see-through ones too, where they lie inside the frame.
     */
    fun pixelsOn(frame: PixelImage): List<Pixel> {
        val pixels = PackedPixels.Builder(frame)
        liftedFrom?.let { area -> for (y in area.top until area.bottom) for (x in area.left until area.right) pixels.add(x, y, PixelImage.TRANSPARENT) }
        for (y in 0 until image.height) for (x in 0 until image.width) pixels.add(position.x + x, position.y + y, image[x, y])
        return pixels.build()
    }
}

/**
 * What is drawn but not read back yet, as one image to lay over the frame in one go: [bitmap], its top left at pixel
 * [left], [top].
 */
internal class SpriteOverlay(
    val left: Int,
    val top: Int,
    val bitmap: ImageBitmap,
)

/**
 * The overlay showing [pixels], only as large as they reach, so a small shape on a large image costs little as it is
 * dragged: see-through pixels (what the eraser takes) as the checkerboard's light gray, so they show as erased. Null for
 * none.
 */
internal fun overlayOf(pixels: List<Pixel>): SpriteOverlay? {
    if (pixels.isEmpty()) return null
    var left = Int.MAX_VALUE
    var top = Int.MAX_VALUE
    var right = 0
    var bottom = 0
    pixels.forEachPixel { x, y, _ ->
        left = minOf(left, x)
        top = minOf(top, y)
        right = maxOf(right, x)
        bottom = maxOf(bottom, y)
    }
    val width = right - left + 1
    val height = bottom - top + 1
    val bytes = ByteArray(width * height * BYTES_PER_PIXEL)
    pixels.forEachPixel { x, y, color -> bytes.setPixel((y - top) * width + x - left, if (color == PixelImage.TRANSPARENT) ERASED else color) }
    return SpriteOverlay(left, top, imageBitmapOf(width, height, bytes))
}

private const val ERASED = 0xFFCCCCCC.toInt()
