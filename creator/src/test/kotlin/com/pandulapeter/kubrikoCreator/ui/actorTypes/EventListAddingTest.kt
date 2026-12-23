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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class EventListAddingTest {
    private val ball = ActorTypeDefinition(name = "Ball")

    @Test
    fun theEventsToAddAreSearchedAndEnterAddsTheClosestMatch() = uiTest(width = 420, height = 520) {
        val added = mutableListOf<EventType>()
        showing {
            EventList(
                addableEvents = addableEventsOf(EventType.entries, listOf("explode")),
                events = emptyList(),
                scope = BlockScope.of(ball, listOf(ball)),
                keys = emptyList(),
                isRecentlyAdded = { false },
                selectedIndex = null,
                onSelected = {},
                onAdded = { added += it.type },
                onMoved = null,
                onRemoved = {},
            )
        }
        onNodeWithContentDescription("Add Event").performClick()
        onNode(hasSetTextAction()).performTextInput("key is pressed")
        onNodeWithText("When a key is released").assertDoesNotExist()
        saveSnapshot("event-list-adding")
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf(EventType.KEY_PRESSED), added)
    }

    @Test
    fun aTypeWithoutEventsOffersToAddOneUnderWhatItSays() = uiTest(width = 1280, height = 720) {
        val edited = EditedType(ball)
        showing(ThemeChoice.LIGHT) { edited.Editor() }
        saveSnapshot("event-list-empty")
        onNodeWithText("Add Event").performClick()
        onNodeWithText("When added to the Scene").performClick()
        mainClock.autoAdvance = false
        mainClock.advanceTimeBy(300)
        saveSnapshot("event-blocks-empty")
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(listOf(EventType.ADDED_TO_SCENE), edited.current.events.map { it.type })
        onNodeWithText("Add Event").assertDoesNotExist()
    }
}
