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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class LocalValuesSectionTest {

    private val speed = PropertyDefinition.Number("speed")
    private val steps = PropertyDefinition.Number("steps")
    private val event = EventDefinition(type = EventType.EVERY_FRAME, locals = listOf(speed, steps))
    private val ball = ActorTypeDefinition(name = "Ball", events = listOf(event))

    @Test
    fun aFieldBeingEditedStaysWithItsLocalValueWhenOneAboveItIsRemoved() = uiTest(width = 520, height = 400) {
        var shown by mutableStateOf(event)
        showing {
            LocalValuesSection(
                event = shown,
                eventIndex = 0,
                scope = BlockScope.of(ball, listOf(ball)),
                actions = BlockTypeEditorActions(ball, onCommand = { _, _ -> }, onCommandIfValid = { null }),
            )
        }
        onAllNodes(hasSetTextAction())[2].performClick()
        shown = event.copy(locals = listOf(steps))
        waitForIdle()
        onAllNodes(hasSetTextAction())[0].assertTextContains("steps").assertIsFocused()
    }
}
