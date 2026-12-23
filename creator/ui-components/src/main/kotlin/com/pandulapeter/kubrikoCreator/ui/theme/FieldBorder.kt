/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * The border of a field: an error's color whatever else is going on, the brand's while it is focused, and otherwise a line
 * quiet enough for a panel full of fields, stronger under the pointer.
 */
internal fun ColorScheme.fieldBorder(
    isError: Boolean = false,
    isFocused: Boolean = false,
    isHovered: Boolean = false,
): Color = when {
    isError -> error
    isFocused -> primary
    isHovered -> outline
    surface.luminance() < 0.5f -> Color(0xFF5A5C67)
    else -> Color(0xFFA9A9BA)
}
