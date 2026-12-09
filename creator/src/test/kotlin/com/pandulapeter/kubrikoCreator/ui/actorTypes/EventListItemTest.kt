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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class EventListItemTest {
    private val ball = ActorTypeDefinition(name = "Ball", events = listOf(EventDefinition(type = EventType.EVERY_FRAME)))

    @Test
    fun theSelectedEventsRemoveButtonShowsOnlyWhilePointedAt() = uiTest(width = 360, height = 120) {
        var removed = 0
        showing {
            EventListItem(
                event = ball.events.single(),
                scope = BlockScope.of(ball, listOf(ball)),
                key = 1L,
                isSelected = true,
                dragState = null,
                isDropAbove = false,
                isDropBelow = false,
                onClick = {},
                onRemove = { removed++ },
                flashKey = null,
            )
        }
        saveSnapshot("event-list-item-selected")
        onNodeWithText("Every frame").performMouseInput { moveTo(center) }
        waitForIdle()
        saveSnapshot("event-list-item-pointed-at")
        onNodeWithContentDescription("Remove the Event").performClick()
        assertEquals(1, removed)
    }
}
