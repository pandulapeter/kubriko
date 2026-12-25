/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.screenplay

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.LocalPlaceOpening
import com.pandulapeter.kubrikoCreator.ui.PlaceOpening
import com.pandulapeter.kubrikoCreator.ui.assistant.LocalWritersRoom
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.withSelection
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PageBeatsRowTest {
    private val story = ManagerTypeDefinition(
        "Story",
        events = listOf(
            EventDefinition(EventType.EVERY_FRAME),
            EventDefinition(EventType.BEAT, name = "Opening", page = "hero"),
            EventDefinition(EventType.BEAT, name = "Middle"),
            EventDefinition(EventType.BEAT, name = "Closing", page = "hero"),
        ),
    )

    @Test
    fun thePagesOfTheBeatsAreFoundWithWhereEachBeatIs() {
        assertEquals(
            mapOf("hero" to listOf(BeatOfPage("Opening", CommandTarget.BlockType("Story", eventIndex = 1)), BeatOfPage("Closing", CommandTarget.BlockType("Story", eventIndex = 3)))),
            beatsOfPages(listOf(story)),
        )
    }

    @Test
    fun aPageShowsItsBeatsAndIsTurnedIntoAStoryOnceItIsSaved() = uiTest(width = 900, height = 320) {
        val prompts = mutableListOf<String>()
        withSelection(listOf(story)) { selection ->
            showing {
                CompositionLocalProvider(
                    LocalBeatsOfPages provides beatsOfPages(listOf(story)),
                    LocalWritersRoom provides { prompts += it },
                    LocalPlaceOpening provides PlaceOpening(selection),
                ) {
                    PageEditor(name = "hero", text = "# The hero\n\nA knight finds a sword.\n", onSave = { _, onResult -> onResult(true) })
                }
            }
            onNodeWithText("Beats of this page").assertExists()
            onNodeWithText("Opening").assertIsEnabled()
            onNodeWithText("Middle").assertDoesNotExist()
            saveSnapshot("page-editor-beats")
            onNodeWithText("Turn into a story with the assistant").performClick()
            assertEquals(1, prompts.size)
            assertEquals(true, "on the page hero " in prompts.single())
            onNodeWithText("Closing").assertIsEnabled().performClick()
            assertEquals(RevealedPlace.InType("Story", eventIndex = 3), selection.revealed.value?.place)
        }
    }

    @Test
    fun aPageIsNotTurnedIntoAStoryWithAiFeaturesOff() = uiTest(width = 900, height = 320) {
        showing {
            CompositionLocalProvider(LocalIsAiEnabled provides false, LocalWritersRoom provides {}) {
                PageEditor(name = "hero", text = "# The hero\n", onSave = { _, onResult -> onResult(true) })
            }
        }
        onNodeWithText("Turn into a story with the assistant").assertDoesNotExist()
        onNodeWithText("Beats of this page").assertDoesNotExist()
    }

    @Test
    fun onlyAPageThatIsThereIsTurnedIntoAStory() = uiTest(width = 900, height = 320) {
        var isPage by mutableStateOf(true)
        var isGone by mutableStateOf(false)
        showing {
            CompositionLocalProvider(LocalWritersRoom provides {}) {
                PageEditor(name = "docs/hero.md", text = "# The hero\n", onSave = { _, onResult -> onResult(true) }, isPage = isPage, isGone = isGone)
            }
        }
        val button = onNodeWithText("Turn into a story with the assistant")
        button.assertExists()
        isPage = false
        waitForIdle()
        button.assertDoesNotExist()
        isPage = true
        isGone = true
        waitForIdle()
        button.assertDoesNotExist()
    }
}
