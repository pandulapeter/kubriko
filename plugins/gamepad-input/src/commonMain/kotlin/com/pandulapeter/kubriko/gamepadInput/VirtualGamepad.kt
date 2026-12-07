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

import com.pandulapeter.kubriko.gamepadInput.implementation.RawGamepadState

/**
 * A gamepad with no controller behind it, connected to a slot through [GamepadInputManager.connectVirtualGamepad]: the
 * game sets its sticks, triggers, and buttons, for a test, a replay, or on-screen controls, and the manager reads them on
 * every tick in place of whatever the platform reports for that slot.
 *
 * Its values are raw, as a controller's are: the manager applies its dead zone to the sticks and its trigger threshold
 * to the triggers, and reports the changes on the next tick, through the same [GamepadInputAware] calls and
 * [GamepadState] as a controller's. Change it on the thread the instance ticks on.
 *
 * @param index The slot it is connected to.
 */
class VirtualGamepad internal constructor(
    val index: Int,
) {
    internal val state = RawGamepadState().apply {
        isConnected = true
        name = DEFAULT_NAME
    }

    /**
     * The name reported as [GamepadState.name].
     */
    var name: String?
        get() = state.name
        set(value) {
            state.name = value
        }

    /**
     * The horizontal position of the left stick, from -1 (fully left) to 1 (fully right).
     */
    var leftStickX: Float
        get() = state.leftStickX
        set(value) {
            state.leftStickX = value
        }

    /**
     * The vertical position of the left stick, from -1 (fully up) to 1 (fully down).
     */
    var leftStickY: Float
        get() = state.leftStickY
        set(value) {
            state.leftStickY = value
        }

    /**
     * The horizontal position of the right stick. See [leftStickX].
     */
    var rightStickX: Float
        get() = state.rightStickX
        set(value) {
            state.rightStickX = value
        }

    /**
     * The vertical position of the right stick. See [leftStickY].
     */
    var rightStickY: Float
        get() = state.rightStickY
        set(value) {
            state.rightStickY = value
        }

    /**
     * How far the left trigger is pulled, from 0 (released) to 1 (fully pulled).
     */
    var leftTrigger: Float
        get() = state.leftTrigger
        set(value) {
            state.leftTrigger = value
        }

    /**
     * How far the right trigger is pulled. See [leftTrigger].
     */
    var rightTrigger: Float
        get() = state.rightTrigger
        set(value) {
            state.rightTrigger = value
        }

    /**
     * Holds [button] down until [release] lets it go. [GamepadButton.LEFT_TRIGGER] and [GamepadButton.RIGHT_TRIGGER]
     * follow [leftTrigger] and [rightTrigger] instead, as they do for a controller.
     */
    fun press(button: GamepadButton) = state.setButton(button, true)

    /**
     * Lets go of [button].
     */
    fun release(button: GamepadButton) = state.setButton(button, false)

    /**
     * Returns true if [button] is held down by [press].
     */
    fun isPressed(button: GamepadButton) = state.pressedButtons and button.bitMask != 0

    private companion object {
        const val DEFAULT_NAME = "Virtual gamepad"
    }
}
