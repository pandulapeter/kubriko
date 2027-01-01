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
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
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

    /** Reads far more often than a tick does, so that a tap is met in the middle of being written. */
    @Test
    fun everyTapIsReadAsOnePressWhileAnotherThreadWrites() {
        gamepad.releaseInputs()
        val readPresses = AtomicInteger()
        val finishedReads = AtomicInteger()
        val writer = thread(isDaemon = true) {
            repeat(TAP_COUNT) {
                gamepad.setButton(GamepadButton.SOUTH, true)
                gamepad.setButton(GamepadButton.SOUTH, false)
                val readsBefore = finishedReads.get()
                while (finishedReads.get() < readsBefore + 2) Thread.onSpinWait()
            }
        }
        var wasPressed = false
        do {
            val isLastRead = !writer.isAlive
            val buttons = gamepad.takeButtons()
            val isTapped = RawGamepadState.tappedButtonsOf(buttons) != 0
            val isPressed = isTapped || RawGamepadState.heldButtonsOf(buttons) != 0
            if (isTapped || (isPressed && !wasPressed)) readPresses.incrementAndGet()
            wasPressed = isPressed
            finishedReads.incrementAndGet()
        } while (!isLastRead)

        assertEquals(TAP_COUNT, readPresses.get())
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

    private companion object {
        const val TAP_COUNT = 200_000
    }
}
