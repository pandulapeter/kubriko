/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A Manager type whose beats tell a story, in the whole type editor.
 */
@OptIn(ExperimentalTestApi::class)
class StorylineEditorTest {
    private val opening = EventDefinition(
        EventType.BEAT,
        name = "Opening",
        description = "The baker asks for bread",
        journal = "Bring three loaves to the baker.",
        blocks = listOf(TimeBlock.WaitUntil(ConditionDefinition.Number("loaves", Comparison.GREATER_OR_EQUAL, NumberValue.Fixed(3f))), StoryBlock.GoToBeat()),
    )
    private val village = ManagerTypeDefinition(
        name = "Village",
        properties = listOf(PropertyDefinition.Number("loaves")),
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Log("tick"))), opening, EventDefinition(EventType.BEAT, name = "Feast")),
    )

    private fun ComposeUiTest.showingStory(edited: EditedType, isPage: Boolean = false, onFindUsages: (RelationSubject) -> Unit = {}) {
        val cache = TypeEditorContextCache()
        showing {
            CompositionLocalProvider(
                LocalPageViewSetting provides PageViewSetting(isPage = isPage, onChange = {}),
                LocalUsageFinder provides onFindUsages,
            ) {
                edited.Editor(scopeOf = { shown, all -> cache.contextOf(shown, all, sceneNames = emptyList(), audioFiles = null).scope })
            }
        }
    }

    private fun ComposeUiTest.show(event: String) {
        onAllNodesWithText(event).onFirst().performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.pressEnter() {
        onNode(isFocused() and hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
    }

    @Test
    fun aBeatIsChosenAmongThoseOfItsStoryline() = uiTest(width = 1400, height = 900) {
        val edited = EditedType(village)
        showingStory(edited)
        show("Opening")
        onNodeWithText("The story starts with this beat", substring = true).assertExists()
        onNodeWithText("The game shows it only where a Composable of yours reads the journal.").assertExists()
        saveSnapshot("storyline")
        onNodeWithText("Choose a beat").performClick()
        waitForIdle()
        onAllNodesWithText("Feast").onLast().performClick()
        waitForIdle()
        assertEquals(StoryBlock.GoToBeat("Feast"), edited.current.events[1].blocks[1])
        onNodeWithText("Choose a beat").assertDoesNotExist()
        onNodeWithText("Feast no longer exists").assertDoesNotExist()
    }

    @Test
    fun aBeatWithoutBlocksSaysThatItIsOverAndOffersWhatItWaitsFor() = uiTest(width = 1400, height = 900) {
        val edited = EditedType(village)
        showingStory(edited)
        show("Feast")
        onNodeWithText("A beat is over as soon as its Blocks have run", substring = true).assertExists()
        onNodeWithText("The story starts with this beat", substring = true).assertDoesNotExist()
        assertEquals(2, onAllNodesWithText("Wait until").fetchSemanticsNodes().size, "in the empty beat and in the palette")
        assertEquals(2, onAllNodesWithText("Wait for a custom event").fetchSemanticsNodes().size)
        saveSnapshot("storyline-empty-beat")
        onAllNodesWithText("Wait for a custom event").onFirst().performClick()
        waitForIdle()
        assertEquals(listOf<BlockDefinition>(TimeBlock.WaitForEvent()), edited.current.events[2].blocks)
        onNodeWithText("A beat is over as soon as its Blocks have run", substring = true).assertDoesNotExist()
    }

    @Test
    fun anEmptyBeatOffersTheSameOnThePage() = uiTest(width = 1400, height = 900) {
        val edited = EditedType(village)
        showingStory(edited, isPage = true)
        onNodeWithText("A beat is over as soon as its Blocks have run", substring = true).assertExists()
        saveSnapshot("storyline-page")
        onAllNodesWithText("Wait until").onFirst().performClick()
        waitForIdle()
        assertEquals(listOf<BlockDefinition>(TimeBlock.WaitUntil()), edited.current.events[2].blocks)
    }

    @Test
    fun anAddedBeatIsNamedAtOnce() = uiTest(width = 1400, height = 900) {
        val edited = EditedType(ManagerTypeDefinition("Village", events = listOf(EventDefinition(EventType.EVERY_FRAME))))
        showingStory(edited)
        onNodeWithContentDescription("Add Event").performClick()
        waitForIdle()
        onNode(isFocused() and hasSetTextAction()).performTextInput("beat of the story")
        pressEnter()
        assertEquals("Beat", edited.current.events.last().name)
        onNode(hasSetTextAction() and hasText("Beat")).assertIsFocused()
        saveSnapshot("storyline-naming-beat")
        onNode(hasSetTextAction() and hasText("Beat")).performTextInput("Arrival")
        pressEnter()
        assertEquals("Arrival", edited.current.events.last().name, "its default name was selected, so what is typed takes its place")
        assertEquals(0, onAllNodesWithText("Beat").fetchSemanticsNodes().size)
    }

    @Test
    fun aBeatIsRenamedFoundAndDeletedFromItsRow() = uiTest(width = 1400, height = 900) {
        val edited = EditedType(village)
        val asked = mutableListOf<RelationSubject>()
        showingStory(edited) { asked += it }
        fun openMenu() {
            onAllNodesWithText("Opening").onFirst().performMouseInput { rightClick() }
            waitForIdle()
        }
        openMenu()
        onNodeWithText("Delete the beat").assertExists()
        saveSnapshot("storyline-beat-menu")
        onNodeWithText("Find usages").performClick()
        waitForIdle()
        assertEquals(listOf<RelationSubject>(RelationSubject.Beat("Opening")), asked)
        openMenu()
        onNodeWithText("Rename").performClick()
        waitForIdle()
        onNode(hasSetTextAction() and hasText("Opening")).performTextInput("Bread")
        pressEnter()
        assertEquals("Bread", edited.current.events[1].name)
    }
}
