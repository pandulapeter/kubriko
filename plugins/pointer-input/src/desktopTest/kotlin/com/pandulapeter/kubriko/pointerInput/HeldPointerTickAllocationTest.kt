/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.pointerInput

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.testFixtures.BareEngineTick
import com.pandulapeter.kubriko.testFixtures.InterpretedAllocation
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.measureInterpretedAllocatedBytes
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlinx.collections.immutable.PersistentMap
import kotlin.test.Test
import kotlin.test.assertTrue

class HeldPointerTickAllocationTest {

    @Test
    fun aTickWhileAPointerIsHeldAllocatesNoMoreThanABareOne() {
        val bareBytes = measureInterpretedAllocatedBytes(BareEngineTick::class)
        listOf(HeldPointerTick::class, HeldPointerAboveViewportTick::class).forEach {
            val heldPointerBytes = measureInterpretedAllocatedBytes(it)
            assertTrue(heldPointerBytes <= bareBytes, "${it.simpleName} allocates $heldPointerBytes bytes, a bare one $bareBytes.")
        }
    }

    /**
     * A tick after a move makes the immutable map of positions the Actors get, once however often the pointer moved, and
     * a move itself boxes a few IDs.
     */
    @Test
    fun aMoveAllocatesNoMoreThanTheMapOfPositionsNeeds() {
        val oneMove = measureInterpretedAllocatedBytes(MovedPointerTick::class)
        val fiveMoves = measureInterpretedAllocatedBytes(OftenMovedPointerTick::class)
        val oneMoveAboveViewport = measureInterpretedAllocatedBytes(MovedPointerAboveViewportTick::class)
        assertTrue(oneMove <= 528.0, "A move and a tick allocate $oneMove bytes.")
        assertTrue(oneMoveAboveViewport <= 528.0, "A move and a tick allocate $oneMoveAboveViewport bytes above the viewport.")
        assertTrue((fiveMoves - oneMove) / 4 <= 144.0, "A move and a tick allocate $oneMove bytes, five moves and a tick $fiveMoves.")
    }

    object MovedPointerTick : InterpretedAllocation {
        override fun measure() = measureMovedPointerTick(moveCount = 1)
    }

    object MovedPointerAboveViewportTick : InterpretedAllocation {
        override fun measure() = measureMovedPointerTick(moveCount = 1, isActiveAboveViewport = true)
    }

    object OftenMovedPointerTick : InterpretedAllocation {
        override fun measure() = measureMovedPointerTick(moveCount = 5)
    }

    /**
     * A 16 ms tick while a pointer is held, which every Actor aware of pointers hears about.
     */
    object HeldPointerTick : InterpretedAllocation {
        override fun measure() = measureHeldPointerTick(isActiveAboveViewport = false)
    }

    object HeldPointerAboveViewportTick : InterpretedAllocation {
        override fun measure() = measureHeldPointerTick(isActiveAboveViewport = true)
    }

    private companion object {
        fun measureHeldPointerTick(isActiveAboveViewport: Boolean): Double {
            val manager = PointerInputManager.newInstance(isActiveAboveViewport = isActiveAboveViewport)
            return newManualKubriko(ActorManager.newInstance(shouldComposeLayers = false), manager).use { kubriko ->
                val actor = CountingActor()
                kubriko.actorManager.add(actor)
                manager.pressPointer(PointerId(1L), Offset.Zero)
                kubriko.tickUntil { actor.activePointerCount > 0 }
                measureAllocatedBytesPerRun(warmUpRuns = 2_000, measuredRuns = 2_000) { kubriko.tick() }
            }
        }

        fun measureMovedPointerTick(moveCount: Int, isActiveAboveViewport: Boolean = false): Double {
            val manager = PointerInputManager.newInstance(isActiveAboveViewport = isActiveAboveViewport)
            return newManualKubriko(ActorManager.newInstance(shouldComposeLayers = false), manager).use { kubriko ->
                val actor = CountingActor()
                kubriko.actorManager.add(actor)
                manager.pressPointer(PointerId(1L), Offset.Zero)
                kubriko.tickUntil { actor.activePointerCount > 0 }
                var x = 0f
                measureAllocatedBytesPerRun(warmUpRuns = 2_000, measuredRuns = 2_000) {
                    repeat(moveCount) { manager.movePointer(PointerId(1L), Offset(++x, 0f)) }
                    kubriko.tick()
                }
            }
        }
    }

    private class CountingActor : PointerInputAware {
        var activePointerCount = 0

        override fun handleActivePointers(pointers: PersistentMap<PointerId, Offset>) {
            activePointerCount += pointers.size
        }
    }
}
