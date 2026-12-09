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

import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ColorPickerDialogTest {

    @Test
    fun aPaletteSwatchTakesItsColorUntilDoneConfirmsIt() = uiTest(width = 600, height = 600) {
        val picked = mutableListOf<Long>()
        showing {
            ColorPickerDialog(
                initialColor = 0xFFFF0000,
                onColorSelected = { picked += it },
                onDismiss = {},
                palette = listOf(0xFF00FF00, 0x800000FF),
            )
        }
        onNodeWithContentDescription("#800000FF").performClick()
        onNodeWithText("#800000FF").assertExists()
        assertEquals(emptyList(), picked)
        saveSnapshot("color-picker-palette")
        onNodeWithText("Done").performClick()
        assertEquals(listOf(0x800000FFL), picked)
    }
}
