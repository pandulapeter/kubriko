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

import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EventType
import kotlin.test.Test
import kotlin.test.assertEquals

class BlockCategoryTest {

    @Test
    fun everyBlockIsInExactlyOneCategory() {
        val kinds = BlockCategory.entries.flatMap { it.kinds }
        assertEquals(kinds.distinct(), kinds)
        assertEquals(BlockKind.entries.toSet(), kinds.toSet())
    }

    @Test
    fun aManagerTypesCameraTabOffersEveryCameraBlockButFollowing() {
        assertEquals(true, BlockCategory.CAMERA in BlockCategory.availableIn(EventType.GAME_STARTED, BlockTypeKind.MANAGER, hasOther = false))
        assertEquals(
            listOf(BlockKind.MOVE_CAMERA, BlockKind.SHAKE_CAMERA, BlockKind.ZOOM_CAMERA),
            BlockCategory.CAMERA.kinds.filter { it.isAvailableIn(EventType.GAME_STARTED, BlockTypeKind.MANAGER, hasOther = false) },
        )
        assertEquals(BlockCategory.CAMERA.kinds, BlockCategory.CAMERA.kinds.filter { it.isAvailableIn(EventType.EVERY_FRAME, BlockTypeKind.ACTOR, hasOther = false) })
    }

    @Test
    fun aManagerTypeHasAMovementTabOnlyWhereThereIsAnotherActor() {
        assertEquals(listOf(false, true), listOf(false, true).map { BlockCategory.MOVEMENT in BlockCategory.availableIn(EventType.EVERY_FRAME, BlockTypeKind.MANAGER, hasOther = it) })
    }

    @Test
    fun theSizeAndScaleBlocksAreAnActorsOnly() {
        val sizeKinds = listOf(BlockKind.SET_SIZE, BlockKind.SET_SCALE, BlockKind.CHANGE_SCALE)
        assertEquals(sizeKinds, BlockCategory.ACTORS.kinds.filter { it in sizeKinds })
        assertEquals(sizeKinds, sizeKinds.filter { it.isAvailableIn(EventType.EVERY_FRAME, BlockTypeKind.ACTOR, hasOther = false) })
        assertEquals(emptyList(), sizeKinds.filter { it.isAvailableIn(EventType.GAME_STARTED, BlockTypeKind.MANAGER, hasOther = false) })
    }

    @Test
    fun theTimersTabOffersWaitingAndTheFlowTabRepeatingForeverOnlyInARoutine() {
        fun offered(category: BlockCategory, eventType: EventType) = category.kinds.filter { it.isAvailableIn(eventType, BlockTypeKind.ACTOR, hasOther = false) }
        val routineBlocks = listOf(BlockKind.START_ROUTINE, BlockKind.STOP_ROUTINE, BlockKind.START_TIMER, BlockKind.STOP_TIMER)
        assertEquals(listOf(BlockKind.WAIT, BlockKind.WAIT_UNTIL, BlockKind.WAIT_FOR_EVENT) + routineBlocks, offered(BlockCategory.TIMERS, EventType.STATE_ROUTINE))
        assertEquals(listOf(BlockKind.WAIT, BlockKind.WAIT_UNTIL, BlockKind.WAIT_FOR_EVENT) + routineBlocks, offered(BlockCategory.TIMERS, EventType.ROUTINE))
        assertEquals(routineBlocks, offered(BlockCategory.TIMERS, EventType.EVERY_FRAME))
        assertEquals(true, BlockKind.REPEAT_FOREVER in offered(BlockCategory.FLOW, EventType.STATE_ROUTINE))
        assertEquals(false, BlockKind.RUN_PARENT_EVENT in offered(BlockCategory.FLOW, EventType.STATE_ROUTINE))
        assertEquals(false, BlockKind.REPEAT_FOREVER in offered(BlockCategory.FLOW, EventType.EVERY_FRAME))
    }
}
