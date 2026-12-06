/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp

@Composable
internal fun Modifier.dropLines(isAbove: Boolean, isBelow: Boolean): Modifier {
    val color = MaterialTheme.colorScheme.primary
    return drawWithContent {
        drawContent()
        val thickness = DROP_LINE_THICKNESS.toPx()
        if (isAbove) drawRect(color, size = Size(size.width, thickness))
        if (isBelow) drawRect(color, topLeft = Offset(0f, size.height - thickness), size = Size(size.width, thickness))
    }
}

internal val DROP_LINE_THICKNESS = 3.dp
