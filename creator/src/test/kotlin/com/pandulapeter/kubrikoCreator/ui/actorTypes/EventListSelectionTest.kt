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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class EventListSelectionTest {

    @Test
    fun anEventAddedUnderTheListsEndIsScrolledTo() = uiTest(width = 1280, height = 720) {
        val edited = EditedType(ActorTypeDefinition("Ball", events = List(40) { EventDefinition(EventType.TIMER_FINISHED, timer = "timer$it") }))
        showing { edited.Editor() }
        onNodeWithContentDescription("Add Event").performClick()
        onNode(hasSetTextAction() and isFocused()).performTextInput("reaches an edge")
        onNode(hasSetTextAction() and isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNodeWithText("timer0").assertDoesNotExist()
        onAllNodesWithText("When it reaches an edge of the Scene").onFirst().assertIsDisplayed()
    }
}
