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
 * [GamepadState] as a controller's. A button pressed and released since the last tick is reported pressed on the next one, and
 * released on the one after it. A held one released and pressed again since the last tick is reported released and pressed on
 * the next one, a trigger set to 0 and pulled again included, so on-screen controls that are read every frame should only set
 * what has changed rather than let go of everything first. Change it on the thread the instance ticks on.
 *
 * @param index The slot it is connected to.
 */
class VirtualGamepad internal constructor(
    val index: Int,
    triggerThreshold: Float,
    isListening: () -> Boolean,
) {
    internal val state = RawGamepadState(triggerThreshold, isListening).apply {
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
     * Holds [button] down until [release] lets it go. [GamepadButton.LEFT_TRIGGER] and [GamepadButton.RIGHT_TRIGGER] are
     * pulled fully instead, setting [leftTrigger] or [rightTrigger] to 1, since a trigger counts as pressed by how far it
     * is pulled, as for a controller.
     */
    fun press(button: GamepadButton) = setPressed(button, true)

    /**
     * Lets go of [button], letting a trigger go to 0.
     */
    fun release(button: GamepadButton) = setPressed(button, false)

    /**
     * Returns true if [button] is held down, or for [GamepadButton.LEFT_TRIGGER] and [GamepadButton.RIGHT_TRIGGER], if
     * the trigger is pulled at all. Whether the game counts a trigger pulled that little as pressed is the
     * [GamepadInputManager]'s trigger threshold.
     */
    fun isPressed(button: GamepadButton) = when (button) {
        GamepadButton.LEFT_TRIGGER -> leftTrigger > 0f
        GamepadButton.RIGHT_TRIGGER -> rightTrigger > 0f
        else -> state.pressedButtons and button.bitMask != 0
    }

    private fun setPressed(button: GamepadButton, isPressed: Boolean) {
        val triggerValue = if (isPressed) 1f else 0f
        when (button) {
            GamepadButton.LEFT_TRIGGER -> leftTrigger = triggerValue
            GamepadButton.RIGHT_TRIGGER -> rightTrigger = triggerValue
            else -> state.setButton(button, isPressed)
        }
    }

    private companion object {
        const val DEFAULT_NAME = "Virtual gamepad"
    }
}
