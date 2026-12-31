/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gamepadInput.implementation

import com.pandulapeter.kubriko.gamepadInput.GamepadButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RawGamepadStateTest {
    private val gamepad = RawGamepadState().apply {
        isConnected = true
        name = "Pad"
        leftStickX = 1f
        leftStickY = -1f
        rightStickX = 0.5f
        rightStickY = -0.5f
        leftTrigger = 1f
        rightTrigger = 0.5f
        setButton(GamepadButton.SOUTH, true)
        setButton(GamepadButton.DPAD_LEFT, true)
    }

    @Test
    fun releasingTheInputsKeepsTheGamepadConnected() {
        gamepad.releaseInputs()

        assertTrue(gamepad.isConnected)
        assertEquals("Pad", gamepad.name)
        assertNothingIsHeld()
    }

    @Test
    fun resettingDisconnectsTheGamepadAndReleasesItsInputs() {
        gamepad.reset()

        assertFalse(gamepad.isConnected)
        assertNull(gamepad.name)
        assertNothingIsHeld()
    }

    @Test
    fun onlyWhatGoesDownCountsAsATap() {
        gamepad.forgetTaps()
        gamepad.setButton(GamepadButton.SOUTH, true)
        gamepad.leftTrigger = 0.8f
        gamepad.setButton(GamepadButton.SOUTH, false)
        assertEquals(0, gamepad.tappedButtons)

        gamepad.setButton(GamepadButton.SOUTH, true)
        gamepad.setButton(GamepadButton.SOUTH, false)
        gamepad.leftTrigger = 0f
        gamepad.leftTrigger = 0.9f
        gamepad.leftTrigger = 0f
        assertEquals(GamepadButton.SOUTH.bitMask or GamepadButton.LEFT_TRIGGER.bitMask, gamepad.tappedButtons)
    }

    private fun assertNothingIsHeld() {
        assertEquals(0f, gamepad.leftStickX)
        assertEquals(0f, gamepad.leftStickY)
        assertEquals(0f, gamepad.rightStickX)
        assertEquals(0f, gamepad.rightStickY)
        assertEquals(0f, gamepad.leftTrigger)
        assertEquals(0f, gamepad.rightTrigger)
        assertEquals(0, gamepad.pressedButtons)
        assertEquals(0, gamepad.tappedButtons)
    }
}
