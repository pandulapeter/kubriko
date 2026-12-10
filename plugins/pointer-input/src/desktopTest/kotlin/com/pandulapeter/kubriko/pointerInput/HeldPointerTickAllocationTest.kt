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
        val heldPointerBytes = measureInterpretedAllocatedBytes(HeldPointerTick::class)
        val bareBytes = measureInterpretedAllocatedBytes(BareEngineTick::class)
        assertTrue(heldPointerBytes <= bareBytes, "A tick with a held pointer allocates $heldPointerBytes bytes, a bare one $bareBytes.")
    }

    /**
     * A 16 ms tick while a pointer is held, which every Actor aware of pointers hears about.
     */
    object HeldPointerTick : InterpretedAllocation {
        override fun measure(): Double {
            val manager = PointerInputManager.newInstance()
            return newManualKubriko(ActorManager.newInstance(shouldComposeLayers = false), manager).use { kubriko ->
                val actor = CountingActor()
                kubriko.actorManager.add(actor)
                manager.pressPointer(PointerId(1L), Offset.Zero)
                kubriko.tickUntil { actor.activePointerCount > 0 }
                measureAllocatedBytesPerRun(warmUpRuns = 2_000, measuredRuns = 2_000) { kubriko.tick() }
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
