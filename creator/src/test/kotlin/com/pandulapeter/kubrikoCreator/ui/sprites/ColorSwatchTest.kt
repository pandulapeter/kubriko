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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseButton
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ColorSwatchTest {

    @Test
    fun theLeftAndRightButtonsAndTheKeyboardChooseAndTheMiddleButtonDoesNot() = uiTest {
        val chosen = mutableListOf<Boolean>()
        showing { ColorSwatch(color = 0xFFFF0000.toInt(), onChoose = { chosen += it }) }
        val swatch = onNodeWithContentDescription("#FF0000")
        swatch.assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        swatch.performMouseInput {
            moveTo(center)
            press(MouseButton.Tertiary)
            release(MouseButton.Tertiary)
        }
        waitForIdle()
        assertEquals(emptyList(), chosen, "the middle button chooses nothing")
        swatch.performMouseInput {
            moveTo(center)
            press(MouseButton.Primary)
            release(MouseButton.Primary)
        }
        swatch.performMouseInput {
            moveTo(center)
            press(MouseButton.Secondary)
            release(MouseButton.Secondary)
        }
        waitForIdle()
        assertEquals(listOf(false, true), chosen)
        swatch.requestFocus()
        swatch.performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf(false, true, false), chosen)
    }
}
