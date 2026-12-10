/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.keyboardInput

import androidx.compose.ui.input.key.Key
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.testFixtures.BareEngineTick
import com.pandulapeter.kubriko.testFixtures.InterpretedAllocation
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.measureInterpretedAllocatedBytes
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlinx.collections.immutable.ImmutableSet
import kotlin.test.Test
import kotlin.test.assertTrue

class HeldKeyTickAllocationTest {

    @Test
    fun aTickWhileAKeyIsHeldAllocatesNoMoreThanABareOne() {
        val heldKeyBytes = measureInterpretedAllocatedBytes(HeldKeyTick::class)
        val bareBytes = measureInterpretedAllocatedBytes(BareEngineTick::class)
        assertTrue(heldKeyBytes <= bareBytes, "A tick with a held key allocates $heldKeyBytes bytes, a bare one $bareBytes.")
    }

    /**
     * A 16 ms tick while a key is held, which every Actor aware of the keyboard hears about.
     */
    object HeldKeyTick : InterpretedAllocation {
        override fun measure(): Double {
            val manager = KeyboardInputManager.newInstance()
            return newManualKubriko(ActorManager.newInstance(shouldComposeLayers = false), manager).use { kubriko ->
                val actor = CountingActor()
                kubriko.actorManager.add(actor)
                manager.pressKey(Key.A)
                kubriko.tickUntil { actor.activeKeyCount > 0 }
                measureAllocatedBytesPerRun(warmUpRuns = 2_000, measuredRuns = 2_000) { kubriko.tick() }
            }
        }
    }

    private class CountingActor : KeyboardInputAware {
        var activeKeyCount = 0

        override fun handleActiveKeys(activeKeys: ImmutableSet<Key>) {
            activeKeyCount += activeKeys.size
        }
    }
}
