/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.pandulapeter.kubrikoCreator.ui.components.Accent

/**
 * Play's green, kept (faded) while it waits for a build, so it reads as busy rather than unavailable.
 */
@Composable
internal fun playColors(): ButtonColors {
    val content = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color.Black else Color.White
    return ButtonDefaults.buttonColors(
        containerColor = Accent.ACTION.color,
        contentColor = content,
        disabledContainerColor = Accent.ACTION.color.copy(alpha = 0.4f),
        disabledContentColor = MaterialTheme.colorScheme.onSurface,
    )
}
