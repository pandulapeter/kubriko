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
import kotlin.concurrent.atomics.AtomicLong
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
    val isListening: () -> Boolean = { true },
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

    /**
     * The buttons held in the lower half, and the ones that went down since the last [takeButtons] in the upper one. They only
     * change together: a tick on another thread that saw one of them first would report a single press twice.
     */
    private val buttons = AtomicLong(0L)

    /**
     * Whether the inputs are from before the game lost the focus. To be cleared by the platform after every complete read, whose
     * thread may not be the one of the tick.
     */
    @Volatile
    var isOutdated = false

    val pressedButtons get() = heldButtonsOf(buttons.load())

    /** The buttons that went down since the last [takeButtons], whether or not they are still held. */
    val tappedButtons get() = tappedButtonsOf(buttons.load())

    private fun isPulled(trigger: Float) = trigger.coerceIn(0f, 1f) > triggerThreshold

    fun setButton(button: GamepadButton, isPressed: Boolean) {
        val heldBit = button.bitMask.toLong()
        if (isPressed) {
            val tappedBit = if (isListening()) heldBit shl Int.SIZE_BITS else 0L
            updateButtons { if (it and heldBit == 0L) it or heldBit or tappedBit else it }
        } else {
            updateButtons { it and heldBit.inv() }
        }
    }

    /**
     * Returns [pressedButtons] and [tappedButtons], to be told apart with [heldButtonsOf] and [tappedButtonsOf], and forgets the
     * latter, so that only what goes down from here on counts.
     */
    fun takeButtons() = updateButtons { it and HELD_BUTTONS }

    fun forgetTaps() {
        takeButtons()
    }

    /** Returns the previous value. */
    private inline fun updateButtons(update: (Long) -> Long): Long {
        while (true) {
            val previous = buttons.load()
            val next = update(previous)
            if (next == previous || buttons.compareAndSet(previous, next)) return previous
        }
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
        buttons.store(0L)
        isOutdated = false
    }

    companion object {
        private const val HELD_BUTTONS = 0xFFFFFFFFL

        fun heldButtonsOf(buttons: Long) = buttons.toInt()

        fun tappedButtonsOf(buttons: Long) = (buttons ushr Int.SIZE_BITS).toInt()
    }
}
