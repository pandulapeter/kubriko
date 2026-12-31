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

import com.pandulapeter.kubriko.manager.Manager
import kotlinx.coroutines.flow.StateFlow

/**
 * Manager responsible for handling gamepad input.
 *
 * It polls every connected gamepad once per tick and exposes their state through a layout that is the same on
 * all platforms, so a game only has to be written against [GamepadButton] and [GamepadState].
 *
 * A button pressed and let go of between two ticks counts as pressed on the next one, and as released on the one after it. So
 * does the button of a trigger, though [GamepadState] only has how far a trigger is pulled at the tick. That holds however far
 * apart the ticks are, a stopped [com.pandulapeter.kubriko.helpers.TickSource] included, but not for what is tapped while the
 * game is unfocused. Only the web misses a tap during a tick that keeps the page's single thread busy.
 */
sealed class GamepadInputManager(
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : Manager(
    isLoggingEnabled = isLoggingEnabled,
    instanceNameForLogging = instanceNameForLogging,
    classNameForLogging = "GamepadInputManager",
) {

    /**
     * The state of every gamepad slot, always [MAX_GAMEPAD_COUNT] entries long and ordered by slot index.
     *
     * The entries are reused across ticks and mutated in place, so this is a plain list rather than a
     * [StateFlow] - observe [connectedGamepadCount] to react to gamepads being plugged in or unplugged.
     */
    abstract val gamepads: List<GamepadState>

    /**
     * How many gamepads are currently connected.
     */
    abstract val connectedGamepadCount: StateFlow<Int>

    /**
     * Whether the gamepad drives Compose's focus system: the left stick and the directional pad move the focus
     * between the focusable Composables of the whole window, and [GamepadButton.SOUTH] activates the focused
     * one - see [onGamepadActivation], which is how a control says what activating it does.
     *
     * Focus traversal itself is Compose's own ([FocusManager.moveFocus]), so a menu is walked in the order and
     * the geometry Compose already resolves, and the same focus that a keyboard's arrow keys move. The
     * repeating while a direction is held matches what a held arrow key does.
     *
     * Off by default, because a game reading the same stick would otherwise have every push also move the focus
     * around the UI behind it. Turn it on for as long as a menu is on screen and off again once the game takes
     * its controls back; the focus stops moving the moment it goes off, wherever it had got to.
     *
     * Needs the [Kubriko] instance this manager belongs to to be both composed and running, the same as every
     * other gamepad value: the state a stopped instance holds is the state it stopped with.
     */
    abstract var isFocusNavigationEnabled: Boolean

    /**
     * Returns true if the specified [button] of the gamepad in the specified [gamepadIndex] slot is currently
     * pressed. Returns false for empty slots and for indices outside [MAX_GAMEPAD_COUNT].
     */
    abstract fun isButtonPressed(gamepadIndex: Int, button: GamepadButton): Boolean

    /**
     * Connects a [VirtualGamepad] to the [gamepadIndex] slot, for input with no controller behind it, such as a test, a
     * replay, or on-screen controls. From the next tick on, the slot reports the virtual gamepad's values in place of the
     * platform's: it is connected ([GamepadInputAware.onGamepadConnected] is called unless a controller already was),
     * and its sticks, triggers, and buttons are the ones set on what this returns. Works without a viewport too, on every
     * platform. A slot that already has one returns that one. Call it on the thread the instance ticks on.
     *
     * @param gamepadIndex The slot, from 0 to [MAX_GAMEPAD_COUNT] (exclusive).
     * @return The virtual gamepad of the slot, with nothing pressed when it is new.
     * @throws IllegalArgumentException If [gamepadIndex] is outside the slots.
     */
    abstract fun connectVirtualGamepad(gamepadIndex: Int): VirtualGamepad

    /**
     * Disconnects the [VirtualGamepad] of the [gamepadIndex] slot, if it has one: from the next tick on, the slot reports
     * what the platform does again, so it is reported disconnected, with every held button released, unless a controller
     * is connected to it. Call it on the thread the instance ticks on.
     *
     * @param gamepadIndex The slot whose virtual gamepad to disconnect. Indices outside the slots are ignored.
     */
    abstract fun disconnectVirtualGamepad(gamepadIndex: Int)

    /**
     * The [onGamepadActivation] targets that are focused, innermost last. One focus system only ever has one of
     * them focused, but a popup brings a focus system of its own, and the control that opened it goes on holding
     * the focus behind it - so this is a stack, and dismissing the popup leaves that control current again
     * without it having to be focused a second time.
     */
    private val focusedActivationTargets = mutableListOf<GamepadActivationNode>()

    internal val focusedActivationTarget get() = focusedActivationTargets.lastOrNull()

    internal fun onActivationTargetFocused(node: GamepadActivationNode) {
        focusedActivationTargets.remove(node)
        focusedActivationTargets.add(node)
    }

    internal fun onActivationTargetUnfocused(node: GamepadActivationNode) {
        focusedActivationTargets.remove(node)
    }

    /**
     * The compositions the sticks could be driving, innermost last: the window's own, plus one for every `Popup`
     * or `Dialog` currently hosting navigation (see [GamepadFocusNavigationHost]). A stack rather than a single
     * slot so that dismissing a popup hands the sticks back to whatever opened it.
     */
    internal val focusNavigationHosts = mutableListOf<GamepadFocusNavigationHostState>()

    internal fun onFocusNavigationHostAttached(host: GamepadFocusNavigationHostState) {
        focusNavigationHosts.add(host)
    }

    internal fun onFocusNavigationHostDetached(host: GamepadFocusNavigationHostState) {
        focusNavigationHosts.remove(host)
    }

    companion object {
        /**
         * The number of gamepad slots the manager tracks.
         */
        const val MAX_GAMEPAD_COUNT = 4

        /**
         * The default fraction of the range of a stick that is treated as its center.
         */
        const val DEFAULT_DEAD_ZONE = 0.15f

        /**
         * The default fraction a trigger has to be pulled to count as a pressed [GamepadButton.LEFT_TRIGGER] or
         * [GamepadButton.RIGHT_TRIGGER].
         */
        const val DEFAULT_TRIGGER_THRESHOLD = 0.5f

        /**
         * Creates a new [GamepadInputManager] instance.
         *
         * @param deadZone The fraction of the range of a stick that is treated as its center. Values within the
         * dead zone are reported as zero, and values outside it are rescaled so that the full range stays
         * reachable. Must be between 0 (inclusive) and 1 (exclusive).
         * @param triggerThreshold How far a trigger has to be pulled to count as a pressed button. Only affects
         * the digital [GamepadButton.LEFT_TRIGGER] and [GamepadButton.RIGHT_TRIGGER] values, never the analog
         * [GamepadState.leftTrigger] and [GamepadState.rightTrigger] ones.
         * @param isLoggingEnabled Whether to enable logging for this manager.
         * @param instanceNameForLogging Optional name for logging purposes.
         */
        fun newInstance(
            deadZone: Float = DEFAULT_DEAD_ZONE,
            triggerThreshold: Float = DEFAULT_TRIGGER_THRESHOLD,
            isLoggingEnabled: Boolean = false,
            instanceNameForLogging: String? = null,
        ): GamepadInputManager = GamepadInputManagerImpl(
            deadZone = deadZone.coerceIn(0f, 0.99f),
            triggerThreshold = triggerThreshold.coerceIn(0f, 1f),
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = instanceNameForLogging,
        )
    }
}
