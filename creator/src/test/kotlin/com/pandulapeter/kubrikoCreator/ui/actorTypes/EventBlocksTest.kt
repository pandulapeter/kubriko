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
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class EventBlocksTest {

    private val spawn = EventDefinition(type = EventType.TIMER_FINISHED, timer = "spawn")
    private val blink = EventDefinition(type = EventType.TIMER_FINISHED, timer = "blink")
    private val enemy = ActorTypeDefinition(name = "Enemy", events = listOf(spawn, blink))

    @Test
    fun aTimerBeingNamedIsLeftBehindWhenAnotherEventIsShown() = uiTest(width = 640, height = 300) {
        var shown by mutableStateOf(spawn to 0)
        showing {
            EventBlocks(
                event = shown.first,
                scope = BlockScope.of(enemy, listOf(enemy)),
                onKeyChange = {},
                onTimerChange = {},
                onTimerRename = { _, _ -> },
                onTimerDelete = {},
                onRoutineRename = { _, _ -> },
                onStateChange = {},
                onOtherActorTypeChange = {},
                onCustomEventChange = {},
                dragState = BlockDragState(onDrop = { _, _ -> }),
                onBlockChange = { _, _ -> },
                rangeActions = BlockRangeActions({ "Enemy" }, eventIndex = 0, currentBlocks = { null }, onCommandIfValid = { null }),
                listIdentity = shown.second,
            )
        }
        onNodeWithText("spawn").performClick()
        onNodeWithText("New Timer…").performClick()
        onNode(hasSetTextAction()).assertExists()
        shown = blink to 1
        waitForIdle()
        onNode(hasSetTextAction()).assertDoesNotExist()
        onNodeWithText("blink").assertExists()
    }
}
