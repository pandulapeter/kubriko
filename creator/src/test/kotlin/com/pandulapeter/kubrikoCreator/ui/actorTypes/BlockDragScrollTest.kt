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

import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class BlockDragScrollTest {

    private val event = EventDefinition(type = EventType.EVERY_FRAME, blocks = List(40) { BlockKind.STOP.createDefault() })
    private val ball = ActorTypeDefinition(name = "Ball", events = listOf(event))

    @Test
    fun aBlockDraggedPastTheBottomIsDroppedAfterTheListScrolledItsRowAway() = dragFirstBlock(toBottom = true, frames = 240) { gap -> assertTrue(gap > 10, "dropped into gap $gap") }

    @Test
    fun aBlockDraggedWithinTheListIsDropped() = dragFirstBlock(toBottom = false, frames = 2) { gap -> assertEquals(2, gap) }

    private fun dragFirstBlock(toBottom: Boolean, frames: Int, checkGap: (Int) -> Unit) = uiTest(width = 640, height = 300) {
        val gaps = mutableListOf<Int>()
        showing {
            EventBlocks(
                event = event,
                scope = BlockScope.of(ball, listOf(ball)),
                onKeyChange = {},
                onTimerChange = {},
                onTimerRename = { _, _ -> },
                onTimerDelete = {},
                onRoutineRename = { _, _ -> },
                onStateChange = {},
                onOtherActorTypeChange = {},
                onCustomEventChange = {},
                dragState = remember { BlockDragState(onDrop = { _, gap -> gaps += gap }) },
                onBlockChange = { _, _ -> },
                rangeActions = BlockRangeActions({ "Ball" }, eventIndex = 0, currentBlocks = { null }, onCommandIfValid = { null }),
            )
        }
        val rootHeight = onRoot().getBoundsInRoot().bottom.value
        val handle = onAllNodesWithContentDescription("Drag to move")[0]
        val handleTop = handle.getBoundsInRoot().top.value
        mainClock.autoAdvance = false
        handle.performMouseInput {
            moveTo(center)
            press()
            moveBy(Offset(0f, 30f))
            moveTo(Offset(center.x, if (toBottom) rootHeight - 4f - handleTop else center.y + 80f))
        }
        repeat(frames) { mainClock.advanceTimeByFrame() }
        onRoot().performMouseInput { release() }
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(1, gaps.size)
        checkGap(gaps.single())
    }
}
