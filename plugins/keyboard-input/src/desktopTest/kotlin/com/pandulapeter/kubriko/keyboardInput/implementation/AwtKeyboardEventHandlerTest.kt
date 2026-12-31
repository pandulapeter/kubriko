/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.keyboardInput.implementation

import androidx.compose.ui.input.key.Key
import java.awt.AWTEvent
import java.awt.Component
import java.awt.event.InputEvent.ALT_DOWN_MASK
import java.awt.event.InputEvent.CTRL_DOWN_MASK
import java.awt.event.InputEvent.META_DOWN_MASK
import java.awt.event.InputEvent.SHIFT_DOWN_MASK
import java.awt.event.KeyEvent
import java.awt.event.KeyEvent.KEY_LOCATION_LEFT
import java.awt.event.KeyEvent.KEY_LOCATION_RIGHT
import java.awt.event.KeyEvent.KEY_LOCATION_STANDARD
import java.awt.event.KeyEvent.KEY_PRESSED
import java.awt.event.KeyEvent.KEY_RELEASED
import java.awt.event.KeyEvent.VK_A
import java.awt.event.KeyEvent.VK_ALT
import java.awt.event.KeyEvent.VK_CONTROL
import java.awt.event.KeyEvent.VK_META
import java.awt.event.KeyEvent.VK_SHIFT
import java.awt.event.WindowEvent
import kotlin.test.Test
import kotlin.test.assertEquals

/** Both Shifts held, one after the other let go of, in the events each system's AWT tells of that. */
class AwtKeyboardEventHandlerTest {
    private val component = object : Component() {}
    private val heldKeys = mutableSetOf<Key>()

    private fun handler(isEveryReleaseTold: Boolean) = AwtKeyboardEventHandler(heldKeys::add, heldKeys::remove, isEveryReleaseTold)

    private fun AwtKeyboardEventHandler.send(id: Int, keyCode: Int, location: Int, modifiers: Int): Set<Key> {
        eventDispatched(KeyEvent(component, id, 0L, modifiers, keyCode, KeyEvent.CHAR_UNDEFINED, location))
        return heldKeys.toSet()
    }

    /** X11 says of every Shift event the opposite of what was down before it. */
    @Test
    fun onLinuxShiftIsHeldUntilBothAreReleased() {
        val handler = handler(isEveryReleaseTold = true)

        handler.send(KEY_PRESSED, VK_SHIFT, KEY_LOCATION_LEFT, SHIFT_DOWN_MASK)
        handler.send(KEY_PRESSED, VK_SHIFT, KEY_LOCATION_RIGHT, 0)

        assertEquals(setOf(Key.ShiftLeft), handler.send(KEY_RELEASED, VK_SHIFT, KEY_LOCATION_RIGHT, 0))
        assertEquals(setOf(Key.ShiftLeft, Key.A), handler.send(KEY_PRESSED, VK_A, KEY_LOCATION_STANDARD, SHIFT_DOWN_MASK))
        assertEquals(setOf(Key.A), handler.send(KEY_RELEASED, VK_SHIFT, KEY_LOCATION_LEFT, 0))
    }

    @Test
    fun aReleaseThatWentToAnotherWindowDoesNotKeepShiftHeld() {
        val handler = handler(isEveryReleaseTold = true)
        handler.send(KEY_PRESSED, VK_SHIFT, KEY_LOCATION_LEFT, SHIFT_DOWN_MASK)
        handler.send(KEY_PRESSED, VK_SHIFT, KEY_LOCATION_RIGHT, 0)
        handler.send(KEY_RELEASED, VK_SHIFT, KEY_LOCATION_RIGHT, 0)

        assertEquals(setOf(Key.A), handler.send(KEY_PRESSED, VK_A, KEY_LOCATION_STANDARD, 0))
    }

    @Test
    fun afterTheFocusWasLostWithBothShiftsHeldOneIsReleasedWithItsOwnRelease() {
        val handler = handler(isEveryReleaseTold = true)
        handler.send(KEY_PRESSED, VK_SHIFT, KEY_LOCATION_LEFT, SHIFT_DOWN_MASK)
        handler.send(KEY_PRESSED, VK_SHIFT, KEY_LOCATION_RIGHT, 0)

        handler.eventDispatched(object : AWTEvent(component, WindowEvent.WINDOW_LOST_FOCUS) {})
        handler.send(KEY_PRESSED, VK_SHIFT, KEY_LOCATION_LEFT, SHIFT_DOWN_MASK)

        assertEquals(emptySet(), handler.send(KEY_RELEASED, VK_SHIFT, KEY_LOCATION_LEFT, 0))
    }

    @Test
    fun anotherKeysEventTellsTheFourModifiersApart() {
        val maskByKeyCode = mapOf(VK_SHIFT to SHIFT_DOWN_MASK, VK_CONTROL to CTRL_DOWN_MASK, VK_ALT to ALT_DOWN_MASK, VK_META to META_DOWN_MASK)
        maskByKeyCode.forEach { (keyCode, mask) ->
            val handler = handler(isEveryReleaseTold = true)
            val modifier = handler.send(KEY_PRESSED, keyCode, KEY_LOCATION_LEFT, mask).single()
            handler.send(KEY_PRESSED, keyCode, KEY_LOCATION_RIGHT, 0)
            handler.send(KEY_RELEASED, keyCode, KEY_LOCATION_RIGHT, 0)

            assertEquals(setOf(modifier, Key.A), handler.send(KEY_PRESSED, VK_A, KEY_LOCATION_STANDARD, mask))
            assertEquals(setOf(Key.A), handler.send(KEY_PRESSED, VK_A, KEY_LOCATION_STANDARD, maskByKeyCode.values.sum() - mask))
            heldKeys.clear()
        }
    }

    /** Windows tells of both presses, but only of the last release. */
    @Test
    fun onWindowsTheOnlyReleaseReleasesShift() {
        val handler = handler(isEveryReleaseTold = false)
        handler.send(KEY_PRESSED, VK_SHIFT, KEY_LOCATION_LEFT, SHIFT_DOWN_MASK)
        handler.send(KEY_PRESSED, VK_SHIFT, KEY_LOCATION_RIGHT, SHIFT_DOWN_MASK)

        assertEquals(emptySet(), handler.send(KEY_RELEASED, VK_SHIFT, KEY_LOCATION_RIGHT, 0))
    }

    /** macOS tells of the first press and the last release alone, whichever Shift each was. */
    @Test
    fun onMacOSTheReleaseOfTheOtherShiftReleasesShift() {
        val handler = handler(isEveryReleaseTold = false)
        handler.send(KEY_PRESSED, VK_SHIFT, KEY_LOCATION_LEFT, SHIFT_DOWN_MASK)

        assertEquals(emptySet(), handler.send(KEY_RELEASED, VK_SHIFT, KEY_LOCATION_RIGHT, 0))
    }
}
