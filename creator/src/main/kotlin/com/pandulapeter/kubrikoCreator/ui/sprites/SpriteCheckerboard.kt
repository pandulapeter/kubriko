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

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import com.pandulapeter.kubrikoCreator.ui.components.checkerboardBrush

/**
 * The gray squares that show through see-through pixels, in [bounds], starting at its top left, eight pixels
 * across unless [brush] draws others.
 */
internal fun DrawScope.drawCheckerboard(bounds: Rect, brush: Brush = checkerboard) = translate(bounds.left, bounds.top) { drawRect(brush, size = bounds.size) }

private val checkerboard by lazy { checkerboardBrush(cell = 8) }
