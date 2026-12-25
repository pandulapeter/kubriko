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

import androidx.compose.ui.test.ExperimentalTestApi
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

    @Test
    fun theFactsAreWorkedOutAndWhatIsLeftToTheUserIsSaid() = uiTest(width = 720, height = 640) {
        val played = mutableListOf<List<PropertyDefinition>?>()
        showing { BeatStartDialog(beat = "FeedTheDucks", storyline = storyline, choices = ReferenceChoices(), onPlay = { played += it }, onDismiss = {}) }
        onNodeWithText("Play from FeedTheDucks").assertExists()
        onNodeWithText("FindTheCow", substring = true).assertExists()
        saveSnapshot("beat-start")
        onNodeWithText("Work out again").assertDoesNotExist()
        onNodeWithText("Play").performClick()
        onNodeWithText("Starts on").performClick()
        waitForIdle()
        onNodeWithText("Play").performClick()
        onNodeWithText("Work out again").performClick()
        waitForIdle()
        onNodeWithText("Play").performClick()
        assertEquals(listOf(null, listOf(PropertyDefinition.Number("loaves", 3f), PropertyDefinition.Toggle("hasKey", true)), null), played)
    }
}
