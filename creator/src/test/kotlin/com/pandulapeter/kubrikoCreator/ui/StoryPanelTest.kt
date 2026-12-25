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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.StoryReading
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class StoryPanelTest {
    private val village = StoryReading.Storyline("Village", beat = "GetBread", facts = listOf(StoryReading.Fact("loaves", "2"), StoryReading.Fact("hasKey", "false")))
    private val story = MutableStateFlow<StoryReading?>(null)
    private val lines = listOf(
        ConsoleEntry.Log("The story is at the beat GetBread.", source = "Village", isImportant = false),
        ConsoleEntry.Log("The conversation Greeting started.", source = "Conversations", isImportant = false),
    )

    private fun showing(width: Int, block: ComposeUiTest.() -> Unit) = uiTest(width = width, height = 320) {
        showing {
            Column {
                WorkspaceConsole(
                    lines = remember { MutableStateFlow(ConsoleLines(revision = 2, entries = lines)) },
                    onClear = {},
                    panelLayout = remember { PanelLayout(emptyMap(), { _, _ -> }, {}) },
                    availableHeight = 300.dp,
                    expansion = remember { mutableStateOf(true) },
                    besideLines = { height -> StoryPanel(story, typeNamed = { null }, height = height) },
                )
            }
        }
        block()
    }

    @Test
    fun whereTheStoryIsIsShownBesideTheConsoleWhileTheGameTells() = showing(width = 900) {
        assertEquals(1, story.subscriptionCount.value)
        story.value = StoryReading(listOf(village), StoryReading.Conversation("Greeting", speaker = "Marta", line = "Fresh bread?", choices = listOf("Yes, please", "Not today")))
        waitForIdle()
        listOf("Village", "GetBread", "loaves", "2", "Greeting is being held", "Marta: Fresh bread?", "Not today").forEach { onNodeWithText(it).assertExists() }
        saveSnapshot("story-panel")
        story.value = StoryReading(listOf(village.copy(beat = null, isOver = true)))
        waitForIdle()
        onNodeWithText("The story is over").assertExists()
        onNodeWithText("Greeting is being held").assertDoesNotExist()
        story.value = StoryReading(listOf(village.copy(beat = null)))
        waitForIdle()
        onNodeWithText("Not started yet").assertExists()
        story.value = null
        waitForIdle()
        onNodeWithText("Village").assertDoesNotExist()
    }

    @Test
    fun aNarrowConsoleKeepsItsRoomForTheLinesAndAsksTheGameNothing() = showing(width = 480) {
        story.value = StoryReading(listOf(village))
        waitForIdle()
        onNodeWithText("GetBread").assertDoesNotExist()
        assertEquals(0, story.subscriptionCount.value)
    }
}
