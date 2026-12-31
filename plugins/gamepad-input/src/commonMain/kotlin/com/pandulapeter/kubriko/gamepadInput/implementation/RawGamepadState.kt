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
import com.pandulapeter.kubriko.gamepadInput.GamepadInputManager

/**
 * What a [GamepadEventHandler] writes for a single gamepad slot: values straight from the platform, before the
 * manager applies its dead zone.
 *
 * Sticks use the coordinate system of the engine (positive Y points downwards), triggers run from 0 to 1, and
 * [pressedButtons] is a bit set built from [GamepadButton.bitMask].
 *
 * The triggers are the only inputs that every platform reports differently: some as an axis, some as a button, some as
 * both. Their buttons are derived here from how far they are pulled, which keeps them consistent.
 *
 * @param triggerThreshold How far a trigger has to be pulled to count as pressed.
 * @param isListening Whether what goes down counts as a tap, which it doesn't while the game is unfocused.
 */
internal class RawGamepadState(
    private val triggerThreshold: Float = GamepadInputManager.DEFAULT_TRIGGER_THRESHOLD,
    private val isListening: () -> Boolean = { true },
) {
    var isConnected = false
    var name: String? = null
    var leftStickX = 0f
    var leftStickY = 0f
    var rightStickX = 0f
    var rightStickY = 0f
    var leftTrigger = 0f
        set(value) {
            field = value
            setButton(GamepadButton.LEFT_TRIGGER, isPulled(value))
        }
    var rightTrigger = 0f
        set(value) {
            field = value
            setButton(GamepadButton.RIGHT_TRIGGER, isPulled(value))
        }
    var pressedButtons = 0
        private set

    /** The buttons that went down since the last [forgetTaps], whether or not they are still held. */
    var tappedButtons = 0
        private set

    private fun isPulled(trigger: Float) = trigger.coerceIn(0f, 1f) > triggerThreshold

    fun setButton(button: GamepadButton, isPressed: Boolean) {
        if (isPressed) {
            if (pressedButtons and button.bitMask == 0 && isListening()) {
                tappedButtons = tappedButtons or button.bitMask
            }
            pressedButtons = pressedButtons or button.bitMask
        } else {
            pressedButtons = pressedButtons and button.bitMask.inv()
        }
    }

    /** Called once the game has been told of what went down, so that only what goes down from here on counts. */
    fun forgetTaps() {
        tappedButtons = 0
    }

    fun reset() {
        isConnected = false
        name = null
        releaseInputs()
    }

    /** Lets go of every stick, trigger, and button of a gamepad that stays connected. */
    fun releaseInputs() {
        leftStickX = 0f
        leftStickY = 0f
        rightStickX = 0f
        rightStickY = 0f
        leftTrigger = 0f
        rightTrigger = 0f
        pressedButtons = 0
        forgetTaps()
    }
}
