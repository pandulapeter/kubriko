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

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class WorkspaceConsoleTest {

    @Test
    fun aCollapsedConsoleOffersToRunTheChangedCodeWhileTheGameWaits() = uiTest(width = 800) {
        var runs = 0
        var isWaiting by mutableStateOf(false)
        showing {
            Column {
                WorkspaceConsole(
                    lines = remember { MutableStateFlow(ConsoleLines()) },
                    onClear = {},
                    panelLayout = remember { PanelLayout(emptyMap(), { _, _ -> }, {}) },
                    availableHeight = 600.dp,
                    expansion = remember { mutableStateOf(false) },
                    isGameWaiting = isWaiting,
                    onRunWaitingGame = { runs++ },
                )
            }
        }
        onNodeWithText("Run the changed code").assertDoesNotExist()
        isWaiting = true
        waitForIdle()
        onNodeWithText("Run the changed code").performClick()
        assertEquals(1, runs)
    }

    @Test
    fun aConsoleOpenedByAProblemIsStillOpenWhenItIsComposedAgain() = uiTest {
        val lines = MutableStateFlow(ConsoleLines())
        val expansion = mutableStateOf(false)
        var isShown by mutableStateOf(true)
        showing {
            if (isShown) {
                Column {
                    WorkspaceConsole(
                        lines = lines,
                        onClear = {},
                        panelLayout = PanelLayout(emptyMap(), { _, _ -> }, {}),
                        availableHeight = 600.dp,
                        expansion = expansion,
                    )
                }
            }
        }
        onNodeWithContentDescription("Show the console").assertExists()
        lines.value = ConsoleLines(revision = 1, entries = listOf(ConsoleEntry.Problem("Unresolved reference", location = null)), firstNumber = 0)
        waitForIdle()
        assertTrue(expansion.value)
        isShown = false
        waitForIdle()
        isShown = true
        onNodeWithContentDescription("Hide the console").assertExists()
    }
}
