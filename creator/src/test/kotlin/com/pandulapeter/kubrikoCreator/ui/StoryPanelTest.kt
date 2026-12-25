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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.StoryReading
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class StoryPanelTest {
    private val village = StoryReading.Storyline("Village", beat = "GetBread", facts = listOf(StoryReading.Fact("loaves", "2"), StoryReading.Fact("hasKey", "false")))
    private val story = MutableStateFlow<StoryReading?>(null)
    private val lines = listOf(
        ConsoleEntry.Log("The story is at the beat GetBread.", source = "Village", isImportant = false),
        ConsoleEntry.Log("The conversation Greeting started.", source = "Conversations", isImportant = false),
    )

    private var types by mutableStateOf(emptyList<BlockTypeDefinition>())

    private fun showing(
        width: Int,
        theme: ThemeChoice = ThemeChoice.SYSTEM,
        expansion: MutableState<Boolean> = mutableStateOf(true),
        block: ComposeUiTest.() -> Unit,
    ) = uiTest(width = width, height = 320) {
        showConsole(theme, expansion)
        block()
    }

    private fun ComposeUiTest.showConsole(
        theme: ThemeChoice = ThemeChoice.SYSTEM,
        expansion: MutableState<Boolean> = mutableStateOf(true),
        opening: PlaceOpening = PlaceOpening(),
    ) = showing(theme) {
        CompositionLocalProvider(LocalPlaceTypes provides remember { PlaceTypes { types } }, LocalPlaceOpening provides opening) {
            Column {
                WorkspaceConsole(
                    lines = remember { MutableStateFlow(ConsoleLines(revision = 2, entries = lines)) },
                    onClear = {},
                    panelLayout = remember { PanelLayout(emptyMap(), { _, _ -> }, {}) },
                    availableHeight = 300.dp,
                    expansion = expansion,
                    story = story,
                )
            }
        }
    }

    @Test
    fun whereTheStoryIsIsShownBesideTheConsoleWhileTheGameTells() = showing(width = 900) {
        assertTrue(story.subscriptionCount.value > 0)
        story.value = StoryReading(listOf(village), StoryReading.Conversation("Greeting", speaker = "Marta", line = "Fresh bread?", choices = listOf("Yes, please", "Not today")))
        waitForIdle()
        listOf("Village", "GetBread", "loaves", "2", "Greeting is going on", "Marta: Fresh bread?", "Not today").forEach { onNodeWithText(it).assertExists() }
        saveSnapshot("story-panel")
        story.value = StoryReading(listOf(village.copy(beat = null, isOver = true)))
        waitForIdle()
        onNodeWithText("The story is over").assertExists()
        onNodeWithText("Greeting is going on").assertDoesNotExist()
        story.value = StoryReading(listOf(village.copy(beat = null)))
        waitForIdle()
        onNodeWithText("Not started yet").assertExists()
        story.value = null
        waitForIdle()
        onNodeWithText("Village").assertDoesNotExist()
    }

    @Test
    fun aNarrowConsoleShowsItAboveItsLinesAndKeepsRoomForThem() = showing(width = 480, theme = ThemeChoice.LIGHT) {
        val facts = (1..20).map { StoryReading.Fact("fact$it", "$it") }
        story.value = StoryReading(listOf(village.copy(facts = facts)))
        waitForIdle()
        saveSnapshot("story-panel-narrow-light")
        val beat = onNodeWithText("GetBread").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val line = onNodeWithText("The conversation Greeting started.", substring = true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(beat.bottom <= line.top, "$beat, $line")
    }

    @Test
    fun aCollapsedConsoleSaysWhereTheStoryIsAndOpensOnAClick() {
        val expansion = mutableStateOf(false)
        showing(width = 480, expansion = expansion) {
            onNodeWithText("GetBread").assertDoesNotExist()
            story.value = StoryReading(listOf(village, StoryReading.Storyline("SideStory", beat = "FindTheCat"), StoryReading.Storyline("Intro", isOver = true)), StoryReading.Conversation("Greeting"))
            waitForIdle()
            onNodeWithText("Greeting").assertIsDisplayed()
            saveSnapshot("story-panel-collapsed-narrow")
            onNodeWithText("loaves").assertDoesNotExist()
            onNodeWithText("GetBread, FindTheCat").assertIsDisplayed().performClick()
            waitForIdle()
            assertTrue(expansion.value)
            onNodeWithText("loaves").assertExists()
            onNodeWithText("GetBread, FindTheCat").assertDoesNotExist()
            expansion.value = false
            story.value = StoryReading(listOf(village.copy(beat = null, isOver = true)))
            waitForIdle()
            onNodeWithText("The story is over").assertIsDisplayed()
        }
    }

    @Test
    fun aBeatIsOpenedWhereTheProjectHasItNow() = uiTest(width = 900, height = 320) {
        val beats = listOf("Before", "GetBread").map { EventDefinition(EventType.BEAT, name = it) }
        withSelection(listOf(ManagerTypeDefinition("Village", events = beats))) { selection ->
            showConsole(opening = PlaceOpening(selection))
            story.value = StoryReading(listOf(village))
            waitForIdle()
            onNodeWithText("GetBread").assertHasNoClickAction()
            types = listOf(ManagerTypeDefinition("Village", events = beats))
            waitForIdle()
            onNodeWithText("GetBread").performClick()
            assertEquals(RevealedPlace.InType("Village", eventIndex = 1), selection.revealed.value?.place)
            types = listOf(ManagerTypeDefinition("Village", events = beats.reversed()))
            waitForIdle()
            onNodeWithText("GetBread").performClick()
            assertEquals(RevealedPlace.InType("Village", eventIndex = 0), selection.revealed.value?.place)
        }
    }
}
