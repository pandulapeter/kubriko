/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Draws the gray checkerboard that shows through translucent colors drawn on top.
 */
public fun Modifier.checkerboard(squareSize: Dp = 6.dp): Modifier = drawWithCache {
    val brush = checkerboardBrush(squareSize.toPx().roundToInt())
    onDrawBehind { drawRect(brush) }
}

/**
 * Squares of [cell] pixels in two colors, [light] at the top left, repeated without end as one image, so that covering any
 * area costs a single draw. Keep it rather than making one for every frame.
 */
public fun checkerboardBrush(cell: Int, light: Color = CHECKERBOARD_LIGHT, dark: Color = CHECKERBOARD_DARK): Brush = ShaderBrush(ImageShader(checkerTile(light, dark, cell.coerceAtLeast(1)), TileMode.Repeated, TileMode.Repeated))

/**
 * Two cells of [cell] pixels each way, [light] at the top left and bottom right and [dark] in the other two, which
 * repeated is a checkerboard.
 */
internal fun checkerTile(light: Color, dark: Color, cell: Int): ImageBitmap {
    val tile = ImageBitmap(cell * 2, cell * 2)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(tile), Size(cell * 2f, cell * 2f)) {
        drawRect(light)
        drawRect(dark, topLeft = Offset(cell.toFloat(), 0f), size = Size(cell.toFloat(), cell.toFloat()))
        drawRect(dark, topLeft = Offset(0f, cell.toFloat()), size = Size(cell.toFloat(), cell.toFloat()))
    }
    return tile.also { it.asSkiaBitmap().setImmutable() }
}

/**
 * The lighter gray of the checkerboard behind see-through colors.
 */
public val CHECKERBOARD_LIGHT: Color = Color(0xFFCCCCCC)
private val CHECKERBOARD_DARK = Color(0xFF999999)
