/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubriko.helpers.extensions.markImmutable

/**
 * What the Scene editor's canvas shows where the Scene draws nothing: a checkerboard of two calm colors, as image
 * editors show transparency, since the game's own background differs between platforms, and neither cell is the
 * theme's white or black, so an Actor of either still shows.
 */
@Composable
internal fun rememberEmptySceneBrush(): Brush {
    val light = MaterialTheme.colorScheme.surfaceContainerLow
    val dark = MaterialTheme.colorScheme.surfaceContainerHighest
    val cell = with(LocalDensity.current) { EMPTY_SCENE_CELL.roundToPx() }.coerceAtLeast(1)
    return remember(light, dark, cell) { ShaderBrush(ImageShader(checkerTile(light, dark, cell), TileMode.Repeated, TileMode.Repeated)) }
}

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
    return tile.markImmutable()
}

private val EMPTY_SCENE_CELL = 8.dp
