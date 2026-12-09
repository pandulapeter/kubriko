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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class EventListDragTest {

    private val added = EventDefinition(type = EventType.ADDED_TO_SCENE)
    private val everyFrame = EventDefinition(type = EventType.EVERY_FRAME)
    private val removed = EventDefinition(type = EventType.REMOVED_FROM_SCENE)
    private val ball = ActorTypeDefinition(name = "Ball", events = listOf(added, everyFrame))

    @Test
    fun anEventDraggedWhileAnotherIsAddedMovesItselfFromWhereItIsNow() = uiTest(width = 360, height = 300) {
        val moves = mutableListOf<Pair<Int, Int>>()
        var events by mutableStateOf(listOf(added, everyFrame) to listOf(1L, 2L))
        showing {
            EventList(
                addableEvents = emptyList(),
                events = events.first,
                scope = BlockScope.of(ball, listOf(ball)),
                keys = events.second,
                isRecentlyAdded = { false },
                selectedIndex = null,
                onSelected = {},
                onAdded = {},
                onMoved = { index, target -> moves += index to target },
                onRemoved = {},
            )
        }
        val dragged = onNodeWithText("Every frame").getBoundsInRoot()
        val scale = density.density
        val start = Offset(dragged.left.value * scale + 40f, (dragged.top.value + dragged.bottom.value) / 2f * scale)
        mainClock.autoAdvance = false
        onRoot().performMouseInput {
            moveTo(start)
            press()
            moveTo(start - Offset(0f, 20f))
        }
        repeat(2) { mainClock.advanceTimeByFrame() }
        events = listOf(removed, added, everyFrame) to listOf(3L, 1L, 2L)
        repeat(2) { mainClock.advanceTimeByFrame() }
        val first = onNodeWithText("When it is removed from the Scene").getBoundsInRoot()
        onRoot().performMouseInput {
            moveTo(Offset(start.x, first.top.value * scale + 2f))
        }
        repeat(2) { mainClock.advanceTimeByFrame() }
        onRoot().performMouseInput { release() }
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(listOf(2 to 0), moves)
    }
}
