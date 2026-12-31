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

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import java.awt.AWTEvent
import java.awt.Toolkit
import java.awt.event.AWTEventListener
import java.awt.event.KeyEvent
import java.awt.event.WindowEvent

/**
 * @param isEveryReleaseTold Whether no release of a modifier goes missing, as on Linux, where it says that the modifier is up even
 *   while its other side is held.
 */
internal class AwtKeyboardEventHandler(
    private val onKeyPressed: (Key) -> Unit,
    private val onKeyReleased: (Key) -> Unit,
    private val isEveryReleaseTold: Boolean = System.getProperty("os.name").startsWith("Linux"),
) : KeyboardEventHandler, AWTEventListener {
    private val modifierSides = HeldKeySides<Int>()

    override fun startListening() = Toolkit.getDefaultToolkit().addAWTEventListener(this, AWTEvent.KEY_EVENT_MASK or AWTEvent.WINDOW_FOCUS_EVENT_MASK)

    override fun stopListening() = Toolkit.getDefaultToolkit().removeAWTEventListener(this)

    @Composable
    override fun isValid() = true

    override fun eventDispatched(event: AWTEvent?) {
        if (event is KeyEvent) {
            onKeyEvent(event)
        } else if (event?.id == WindowEvent.WINDOW_LOST_FOCUS) {
            // What is released from now on is told to another window.
            modifierSides.clear()
        }
    }

    private fun onKeyEvent(event: KeyEvent) {
        val key = event.toKey()
        modifierSides.releaseMissed(key, event::isDown).forEach(onKeyReleased)
        if (key == null) return
        when (event.id) {
            KeyEvent.KEY_PRESSED -> {
                if (key in MODIFIERS) modifierSides.press(key, event.keyLocation)
                onKeyPressed(key)
            }

            KeyEvent.KEY_RELEASED -> if (modifierSides.release(key, event.keyLocation, isEveryReleaseTold || event.isDown(key))) onKeyReleased(key)
        }
    }

    private companion object {
        val MODIFIERS = setOf(Key.ShiftLeft, Key.CtrlLeft, Key.AltLeft, Key.MetaLeft)
    }
}

private fun KeyEvent.isDown(modifier: Key) = when (modifier) {
    Key.ShiftLeft -> isShiftDown
    Key.CtrlLeft -> isControlDown
    Key.AltLeft -> isAltDown
    Key.MetaLeft -> isMetaDown
    else -> false
}
