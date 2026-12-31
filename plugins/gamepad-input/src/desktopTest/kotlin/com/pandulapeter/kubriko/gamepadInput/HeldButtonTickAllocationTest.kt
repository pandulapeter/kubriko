/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gamepadInput

import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.testFixtures.BareEngineTick
import com.pandulapeter.kubriko.testFixtures.InterpretedAllocation
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.measureInterpretedAllocatedBytes
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlin.test.Test
import kotlin.test.assertTrue

class HeldButtonTickAllocationTest {

    @Test
    fun aTickWhileAButtonIsHeldAllocatesNoMoreThanABareOne() {
        val heldButtonBytes = measureInterpretedAllocatedBytes(HeldButtonTick::class)
        val bareBytes = measureInterpretedAllocatedBytes(BareEngineTick::class)
        assertTrue(heldButtonBytes <= bareBytes, "A tick with a held button allocates $heldButtonBytes bytes, a bare one $bareBytes.")
    }

    /**
     * A 16 ms tick while a button is held and a stick is tilted, which every Actor aware of gamepads hears about.
     */
    object HeldButtonTick : InterpretedAllocation {
        override fun measure(): Double {
            val manager = GamepadInputManager.newInstance()
            return newManualKubriko(ActorManager.newInstance(shouldComposeLayers = false), manager).use { kubriko ->
                val actor = CountingActor()
                kubriko.actorManager.add(actor)
                manager.connectVirtualGamepad(0).run {
                    press(GamepadButton.SOUTH)
                    leftStickX = 0.5f
                }
                kubriko.tickUntil { actor.heldTickCount > 0 }
                measureAllocatedBytesPerRun(warmUpRuns = 2_000, measuredRuns = 2_000) { kubriko.tick() }
            }
        }
    }

    private class CountingActor : GamepadInputAware {
        var heldTickCount = 0

        override fun handleGamepadState(gamepad: GamepadState) {
            if (gamepad.isPressed(GamepadButton.SOUTH)) heldTickCount++
        }
    }
}
