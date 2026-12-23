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
import kotlin.math.max

/**
 * Puts together what one gamepad reports in two ways, as axes and as keys, on a platform that passes both on as they are.
 *
 * The triggers come as axes, as buttons, or as both, so the two are kept apart and the larger one wins: otherwise a device that sends
 * both would have its analog value flattened to 0 or 1. The directional pad has the same problem: a device without a hat reports it as
 * keys only, and the hat axes of every motion event would otherwise clear at once what those keys set.
 */
internal class GamepadSources {
    private var leftTriggerAxis = 0f
    private var rightTriggerAxis = 0f
    private var leftTriggerKey = 0f
    private var rightTriggerKey = 0f
    private var hatButtons = 0
    private var dpadKeys = 0

    fun reset() {
        leftTriggerAxis = 0f
        rightTriggerAxis = 0f
        leftTriggerKey = 0f
        rightTriggerKey = 0f
        hatButtons = 0
        dpadKeys = 0
    }

    fun applyAxes(
        gamepad: RawGamepadState,
        leftStickX: Float,
        leftStickY: Float,
        rightStickX: Float,
        rightStickY: Float,
        leftTrigger: Float,
        rightTrigger: Float,
        hatX: Float,
        hatY: Float,
    ) {
        gamepad.leftStickX = leftStickX
        gamepad.leftStickY = leftStickY
        gamepad.rightStickX = rightStickX
        gamepad.rightStickY = rightStickY
        leftTriggerAxis = leftTrigger
        rightTriggerAxis = rightTrigger
        applyTriggers(gamepad)
        hatButtons = 0
        if (hatX < -HAT_THRESHOLD) hatButtons = hatButtons or GamepadButton.DPAD_LEFT.bitMask
        if (hatX > HAT_THRESHOLD) hatButtons = hatButtons or GamepadButton.DPAD_RIGHT.bitMask
        if (hatY < -HAT_THRESHOLD) hatButtons = hatButtons or GamepadButton.DPAD_UP.bitMask
        if (hatY > HAT_THRESHOLD) hatButtons = hatButtons or GamepadButton.DPAD_DOWN.bitMask
        applyDpad(gamepad)
    }

    fun releaseAxes(gamepad: RawGamepadState) = applyAxes(
        gamepad = gamepad,
        leftStickX = 0f,
        leftStickY = 0f,
        rightStickX = 0f,
        rightStickY = 0f,
        leftTrigger = 0f,
        rightTrigger = 0f,
        hatX = 0f,
        hatY = 0f,
    )

    fun applyKey(button: GamepadButton, isPressed: Boolean, gamepad: RawGamepadState) {
        when (button) {
            GamepadButton.LEFT_TRIGGER -> {
                leftTriggerKey = if (isPressed) 1f else 0f
                applyTriggers(gamepad)
            }

            GamepadButton.RIGHT_TRIGGER -> {
                rightTriggerKey = if (isPressed) 1f else 0f
                applyTriggers(gamepad)
            }

            in DPAD_BUTTONS -> {
                dpadKeys = if (isPressed) dpadKeys or button.bitMask else dpadKeys and button.bitMask.inv()
                applyDpad(gamepad)
            }

            else -> gamepad.setButton(button, isPressed)
        }
    }

    private fun applyTriggers(gamepad: RawGamepadState) {
        gamepad.leftTrigger = max(leftTriggerAxis, leftTriggerKey)
        gamepad.rightTrigger = max(rightTriggerAxis, rightTriggerKey)
    }

    private fun applyDpad(gamepad: RawGamepadState) {
        val pressedButtons = hatButtons or dpadKeys
        for (button in DPAD_BUTTONS) {
            gamepad.setButton(button, pressedButtons and button.bitMask != 0)
        }
    }

    companion object {
        val DPAD_BUTTONS = arrayOf(
            GamepadButton.DPAD_UP,
            GamepadButton.DPAD_DOWN,
            GamepadButton.DPAD_LEFT,
            GamepadButton.DPAD_RIGHT,
        )
        private const val HAT_THRESHOLD = 0.5f
    }
}
