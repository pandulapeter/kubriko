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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.checkerboardBrush

/**
 * What the Scene editor's canvas shows where the Scene draws nothing: a checkerboard of two calm colors, as image
 * editors show transparency, since the game's own background differs between platforms, and neither cell is the
 * theme's white or black, so an Actor of either still shows.
 */
@Composable
internal fun rememberEmptySceneBrush(): Brush {
    val light = MaterialTheme.colorScheme.surfaceContainerLow
    val dark = MaterialTheme.colorScheme.surfaceContainerHighest
    val cell = with(LocalDensity.current) { EMPTY_SCENE_CELL.roundToPx() }
    return remember(light, dark, cell) { checkerboardBrush(cell, light, dark) }
}

private val EMPTY_SCENE_CELL = 8.dp
