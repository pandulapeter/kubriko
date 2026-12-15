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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.Res
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.ic_close
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * F5 stands for the project's undo, whose real shortcut differs by system.
 */
@OptIn(ExperimentalTestApi::class)
class ProjectBoundKeysTest {
    private var taken = 0
    private val takeF5 = { event: KeyEvent -> (event.key == Key.F5 && event.type == KeyEventType.KeyDown).also { if (it) taken++ } }

    @Composable
    private fun ProjectBound(content: @Composable () -> Unit) = CompositionLocalProvider(LocalProjectBoundKeys provides takeF5, content = content)

    private fun ComposeUiTest.pressF5() {
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.F5) }
        waitForIdle()
    }

    private fun ComposeUiTest.assertShows(text: String) {
        onNode(hasSetTextAction() and hasText(text)).assertExists()
    }

    @Test
    fun aTextAStepBringsBackIsShownEvenWhenItWasTypedBefore() = uiTest {
        var value by mutableStateOf("")
        showing { ProjectBound { BufferedTextField(value = value, onValueChange = {}) } }
        onNode(hasSetTextAction()).performTextInput("a")
        waitForIdle()
        onNode(hasSetTextAction()).performTextInput("b")
        waitForIdle()
        pressF5()
        value = "a"
        waitForIdle()
        assertShows("a")
        assertEquals(1, taken)
    }

    @Test
    fun aNumberAStepBringsBackIsShownEvenWhenItWasTypedBefore() = uiTest {
        var value by mutableStateOf(0f)
        showing { ProjectBound { NumberField(label = null, value = value, onValueChange = {}) } }
        listOf("1", "12").forEach {
            onNode(hasSetTextAction()).performTextReplacement(it)
            waitForIdle()
        }
        pressF5()
        value = 1f
        waitForIdle()
        assertShows("1")
        assertEquals(1, taken)
    }

    @Test
    fun aColorAStepBringsBackIsShownEvenWhenItWasTypedBefore() = uiTest {
        var value by mutableStateOf(0xFF000000)
        showing { ProjectBound { ColorField(color = value, onColorChange = {}) } }
        listOf("#112233", "#445566").forEach {
            onNode(hasSetTextAction()).performTextReplacement(it)
            waitForIdle()
        }
        pressF5()
        value = 0xFF112233
        waitForIdle()
        assertShows("#112233")
        assertEquals(1, taken)
    }

    @Test
    fun aFieldInADialogOpenedFromThereKeepsItsKeys() = uiTest {
        showing {
            ProjectBound {
                CreatorDialog(title = "New sprite", maxWidth = 300.dp, onDismiss = {}, confirmButton = {}) {
                    NumberField(label = null, value = 32f, onValueChange = {})
                }
            }
        }
        onNode(hasSetTextAction()).performTextReplacement("64")
        pressF5()
        assertEquals(0, taken)
    }

    @Test
    fun aFieldOnAPageOfADialogOpenedFromThereKeepsItsKeys() = uiTest(width = 700, height = 400) {
        showing {
            ProjectBound {
                MasterDetailDialog(
                    title = "Settings",
                    pages = listOf(DialogPage(key = "game", icon = Res.drawable.ic_close, title = "Game") { NumberField(label = null, value = 32f, onValueChange = {}) }),
                    onDismiss = {},
                )
            }
        }
        onNode(hasSetTextAction()).performTextReplacement("64")
        pressF5()
        assertEquals(0, taken)
    }
}
