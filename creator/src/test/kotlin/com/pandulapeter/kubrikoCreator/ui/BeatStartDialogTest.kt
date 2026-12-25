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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.actorTypes.ReferenceChoices
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class BeatStartDialogTest {
    private val storyline = ManagerTypeDefinition(
        "Village",
        properties = listOf(PropertyDefinition.Number("loaves"), PropertyDefinition.Toggle("hasKey")),
        events = listOf(
            EventDefinition(EventType.BEAT, name = "GetBread", blocks = listOf(TimeBlock.WaitUntil(ConditionDefinition.Number("loaves", Comparison.GREATER_OR_EQUAL, NumberValue.Fixed(3f))))),
            EventDefinition(EventType.BEAT, name = "FindTheCow", blocks = listOf(TimeBlock.WaitUntil(ConditionDefinition.ActorCount("Cow")))),
            EventDefinition(EventType.BEAT, name = "FeedTheDucks"),
        ),
    )

    private val scenes = ReferenceChoices(sceneNames = listOf("forge", "title"))

    @Test
    fun theFactsAreWorkedOutAndWhatIsLeftToTheUserIsSaid() = uiTest(width = 720, height = 640) {
        val played = mutableListOf<BeatStart>()
        showing { BeatStartDialog(beat = "FeedTheDucks", storyline = storyline, choices = scenes, firstScene = "title", onPlay = { played += it }, onDismiss = {}) }
        onNodeWithText("Play from FeedTheDucks").assertExists()
        onNodeWithText("FindTheCow", substring = true).assertExists()
        saveSnapshot("beat-start")
        onNodeWithText("Work out again").assertDoesNotExist()
        onNodeWithText("Play").performClick()
        onNodeWithText("On at this beat").performClick()
        waitForIdle()
        onNodeWithText("Play").performClick()
        onNodeWithText("Work out again").performClick()
        waitForIdle()
        onNodeWithText("Play").performClick()
        assertEquals(listOf(BeatStart(null, null), BeatStart(listOf(PropertyDefinition.Number("loaves", 3f), PropertyDefinition.Toggle("hasKey", true)), null), BeatStart(null, null)), played)
    }

    @Test
    fun theSceneIsTheGamesFirstUnlessAnotherIsChosenOrKept() = uiTest(width = 720, height = 640) {
        val played = mutableListOf<BeatStart>()
        val kept = storyline.copy(properties = emptyList(), events = storyline.events.map { if (it.name == "FindTheCow") it.copy(startingScene = "forge") else it })
        var beat by mutableStateOf("FeedTheDucks")
        showing { BeatStartDialog(beat = beat, storyline = kept, choices = scenes, firstScene = "title", onPlay = { played += it }, onDismiss = {}) }
        onNodeWithText("The facts by then").assertDoesNotExist()
        onNodeWithText("The game's first, title").performClick()
        waitForIdle()
        saveSnapshot("beat-start-scenes")
        onNodeWithText("forge").performClick()
        waitForIdle()
        onNodeWithText("Play").performClick()
        beat = "FindTheCow"
        waitForIdle()
        onNodeWithText("Play").performClick()
        onNodeWithText("forge").performClick()
        waitForIdle()
        onNodeWithText("The game's first, title").performClick()
        waitForIdle()
        onNodeWithText("Play").performClick()
        assertEquals(listOf(BeatStart(null, "forge"), BeatStart(null, "forge"), BeatStart(null, null)), played)
    }

    @Test
    fun aSceneThatIsGoneIsNotStartedIn() = uiTest(width = 720, height = 480) {
        val kept = storyline.copy(events = listOf(EventDefinition(EventType.BEAT, name = "FeedTheDucks", startingScene = "mill")))
        showing { BeatStartDialog(beat = "FeedTheDucks", storyline = kept, choices = scenes, firstScene = null, onPlay = {}, onDismiss = {}) }
        onNodeWithText("mill", substring = true).assertExists()
        onNodeWithText("Play").assertIsNotEnabled()
    }

    @Test
    fun aChangeSurvivesOneMadeToTheStorylineMeanwhile() = uiTest(width = 720, height = 640) {
        val played = mutableListOf<BeatStart>()
        var current by mutableStateOf(storyline)
        showing { BeatStartDialog(beat = "FeedTheDucks", storyline = current, choices = scenes, firstScene = "title", onPlay = { played += it }, onDismiss = {}) }
        onNodeWithText("On at this beat").performClick()
        waitForIdle()
        current = storyline.copy(properties = storyline.properties + PropertyDefinition.Number("ducks", 5f), description = "Of a village.")
        waitForIdle()
        onNodeWithText("ducks").assertExists()
        onNodeWithText("Play").performClick()
        current = storyline.copy(properties = listOf(PropertyDefinition.Number("loaves"), PropertyDefinition.Number("hasKey")))
        waitForIdle()
        onNodeWithText("Play").performClick()
        assertEquals(listOf(BeatStart(listOf(PropertyDefinition.Number("loaves", 3f), PropertyDefinition.Toggle("hasKey", true)), null), BeatStart(null, null)), played)
    }

    @Test
    fun itFitsANarrowWindowInTheLightTheme() = uiTest(width = 420, height = 600) {
        showing(ThemeChoice.LIGHT) { BeatStartDialog(beat = "FeedTheDucks", storyline = storyline, choices = scenes, firstScene = "acts/first/the-village-square", onPlay = {}, onDismiss = {}) }
        onNodeWithText("Play").assertIsDisplayed()
        onNodeWithText("The game's first, acts/first/the-village-square").assertIsDisplayed()
        saveSnapshot("beat-start-narrow-light")
    }
}
