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
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TypeEditorIconsTest {
    private val added = EventDefinition(type = EventType.ADDED_TO_SCENE)
    private val everyFrame = EventDefinition(type = EventType.EVERY_FRAME)
    private val ball = ActorTypeDefinition(name = "Ball", events = listOf(added))

    @Test
    fun anInheritedEventIsReplacedThroughItsOwnButton() = uiTest(width = 360, height = 240) {
        val overridden = mutableListOf<EventDefinition>()
        showing {
            EventList(
                addableEvents = emptyList(),
                events = ball.events,
                scope = BlockScope.of(ball, listOf(ball)),
                keys = listOf(1L),
                isRecentlyAdded = { false },
                selectedIndex = 0,
                onSelected = {},
                onAdded = {},
                onMoved = null,
                onRemoved = {},
                inheritedEvents = listOf(everyFrame),
                onOverride = { overridden += it },
            )
        }
        saveSnapshot("event-list-icons")
        onNodeWithContentDescription("Replace with an Event of its own").performClick()
        assertEquals(listOf(everyFrame), overridden)
    }

    @Test
    fun changingANumberShowsPlusAndMinus() = uiTest(width = 480, height = 120) {
        showing {
            BlockRow(
                block = BlockDefinition.ChangeNumber(),
                nesting = BlockNesting(0, BlockNesting.Role.PLAIN),
                scope = BlockScope.of(ball, listOf(ball)),
                index = 0,
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = {},
                onRemove = {},
            )
        }
        saveSnapshot("change-number-icon")
    }
}
