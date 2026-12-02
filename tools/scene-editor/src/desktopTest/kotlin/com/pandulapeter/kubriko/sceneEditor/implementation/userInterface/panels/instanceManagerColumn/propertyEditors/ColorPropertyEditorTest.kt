/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.sceneEditor.implementation.userInterface.panels.instanceManagerColumn.propertyEditors

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import com.pandulapeter.kubriko.sceneEditor.implementation.userInterface.panels.settings.ColorEditorMode
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ColorPropertyEditorTest {

    @Test
    fun anIncompleteHexCodeStaysWhileTypingAndACompleteOneIsReported() = runDesktopComposeUiTest(width = 600, height = 600) {
        var value by mutableStateOf(Color.Red)
        val reported = mutableListOf<Color>()
        setContent {
            ColorPropertyEditor(name = "Color", value = value, onValueChanged = { reported += it; value = it }, colorEditorMode = ColorEditorMode.RGB)
        }
        hexField().performClick()
        hexField().performTextClearance()
        hexField().performTextInput("00f")
        waitForIdle()
        hexField().assertTextEquals("00F")
        assertEquals(emptyList(), reported)
        hexField().performTextInput("f00")
        waitForIdle()
        assertEquals(listOf("00FF00"), reported.map { it.toHexString() })
        hexField().assertTextEquals("00FF00")
    }

    @Test
    fun anythingButHexDigitsIsDropped() = runDesktopComposeUiTest(width = 600, height = 600) {
        setContent {
            ColorPropertyEditor(name = "Color", value = Color.Red, onValueChanged = {}, colorEditorMode = ColorEditorMode.RGB)
        }
        hexField().performClick()
        hexField().performTextClearance()
        hexField().performTextInput("#a-b")
        waitForIdle()
        hexField().assertTextEquals("AB")
    }

    @Test
    fun aColorChangedElsewhereReplacesTheText() = runDesktopComposeUiTest(width = 600, height = 600) {
        var value by mutableStateOf(Color.Red)
        setContent {
            ColorPropertyEditor(name = "Color", value = value, onValueChanged = {}, colorEditorMode = ColorEditorMode.RGB)
        }
        value = Color.Blue
        waitForIdle()
        hexField().assertTextEquals("0000FF")
    }

    private fun ComposeUiTest.hexField(): SemanticsNodeInteraction = onAllNodes(hasSetTextAction()).onFirst()
}
