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

class GamepadSourcesTest {
    private val sources = GamepadSources()
    private val gamepad = RawGamepadState()

    private fun move(leftStickX: Float = 0f, leftTrigger: Float = 0f, hatX: Float = 0f, hatY: Float = 0f) =
        sources.applyAxes(gamepad, leftStickX, 0f, 0f, 0f, leftTrigger, rightTrigger = 0f, hatX, hatY)

    @Test
    fun aTriggerReportedAsBothAxisAndKeyHasTheLargerValue() {
        move(leftTrigger = 0.4f)
        assertEquals(0.4f, gamepad.leftTrigger)

        sources.applyKey(GamepadButton.LEFT_TRIGGER, isPressed = true, gamepad)
        assertEquals(1f, gamepad.leftTrigger)

        sources.applyKey(GamepadButton.LEFT_TRIGGER, isPressed = false, gamepad)
        assertEquals(0.4f, gamepad.leftTrigger)
    }

    @Test
    fun aDirectionalPadReportedAsKeysSurvivesMotionEventsWithoutAHat() {
        sources.applyKey(GamepadButton.DPAD_UP, isPressed = true, gamepad)
        move(leftStickX = 0.7f)
        assertEquals(GamepadButton.DPAD_UP.bitMask, gamepad.pressedButtons)

        sources.applyKey(GamepadButton.DPAD_UP, isPressed = false, gamepad)
        assertEquals(0, gamepad.pressedButtons)
        assertEquals(0.7f, gamepad.leftStickX)
    }

    @Test
    fun aHatPressesTheDirectionsItPointsIn() {
        move(hatX = -1f, hatY = 1f)
        assertEquals(GamepadButton.DPAD_LEFT.bitMask or GamepadButton.DPAD_DOWN.bitMask, gamepad.pressedButtons)

        move(hatX = 0.4f)
        assertEquals(0, gamepad.pressedButtons)
    }

    @Test
    fun releasingTheAxesKeepsWhatTheKeysHold() {
        sources.applyKey(GamepadButton.DPAD_UP, isPressed = true, gamepad)
        sources.applyKey(GamepadButton.SOUTH, isPressed = true, gamepad)
        move(leftStickX = 1f, leftTrigger = 1f, hatX = 1f)

        sources.releaseAxes(gamepad)

        assertEquals(0f, gamepad.leftStickX)
        assertEquals(0f, gamepad.leftTrigger)
        assertEquals(GamepadButton.DPAD_UP.bitMask or GamepadButton.SOUTH.bitMask, gamepad.pressedButtons)
    }

    @Test
    fun nothingHeldBeforeAResetComesBack() {
        sources.applyKey(GamepadButton.LEFT_TRIGGER, isPressed = true, gamepad)
        sources.applyKey(GamepadButton.DPAD_UP, isPressed = true, gamepad)
        sources.reset()
        gamepad.reset()

        move()

        assertEquals(0f, gamepad.leftTrigger)
        assertEquals(0, gamepad.pressedButtons)
    }
}
