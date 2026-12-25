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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.workspace.desktopEntryPoints
import com.pandulapeter.kubrikoCreator.workspace.entryPointsOf
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ToolsMenuTest {
    @Test
    fun aToolIsRunAndWhileItRunsStopped() = uiTest {
        val events = mutableListOf<String>()
        var running by mutableStateOf(emptyList<EntryPoint>())
        var tools by mutableStateOf(entryPointsOf(desktopEntryPoints(":app:desktop", ":tools:model-editor", ":tools:region-editor")).tools)
        showing {
            ToolsMenu(
                tools = tools,
                running = running,
                onRun = {
                    events += "run ${it.modulePath}"
                    running = running + it
                },
                onStop = { events += "stop ${it.modulePath}" },
            )
        }
        onNodeWithText("Tools").performClick()
        waitForIdle()
        onNodeWithText("Run app:desktop").assertDoesNotExist()
        onNodeWithText("Run tools:model-editor").performClick()
        waitForIdle()
        onNodeWithText("Tools").performClick()
        waitForIdle()
        onNodeWithText("Run tools:region-editor").assertExists()
        saveSnapshot("tools-menu-running")
        tools = tools.drop(1)
        waitForIdle()
        onNodeWithText("Stop tools:model-editor").performClick()
        waitForIdle()
        assertEquals(listOf("run :tools:model-editor", "stop :tools:model-editor"), events)
    }
}
