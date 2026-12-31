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
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi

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
@OptIn(ExperimentalAtomicApi::class)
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

    @Volatile
    var pressedButtons = 0
        private set
    private val _tappedButtons = AtomicInt(0)

    /** The buttons that went down since the last [takeTaps], whether or not they are still held. */
    val tappedButtons get() = _tappedButtons.load()

    private fun isPulled(trigger: Float) = trigger.coerceIn(0f, 1f) > triggerThreshold

    fun setButton(button: GamepadButton, isPressed: Boolean) {
        if (isPressed) {
            if (pressedButtons and button.bitMask == 0 && isListening()) {
                addTap(button)
            }
            pressedButtons = pressedButtons or button.bitMask
        } else {
            pressedButtons = pressedButtons and button.bitMask.inv()
        }
    }

    private fun addTap(button: GamepadButton) {
        do {
            val taps = _tappedButtons.load()
        } while (!_tappedButtons.compareAndSet(taps, taps or button.bitMask))
    }

    /**
     * Returns [tappedButtons] and forgets them, so that only what goes down from here on counts. To be called after reading
     * [pressedButtons], which changes last: a button that goes down in between, on another thread, then counts once.
     */
    fun takeTaps() = _tappedButtons.exchange(0)

    fun forgetTaps() = _tappedButtons.store(0)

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
