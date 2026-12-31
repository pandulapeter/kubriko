/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.keyboardInput.implementation

import androidx.compose.ui.input.key.Key

/**
 * Turns a browser's key events, told apart by their codes, into one press and one release per key.
 *
 * @param areKeyUpsMissingUnderMeta Whether the browser reports no release of a key let go of while a Meta key is held, as
 *   those on Apple's platforms do. Every other key is then released along with the Meta key: one that is in fact still
 *   held comes back with its next repeated event.
 * @param isEveryReleaseTold Whether no release of a modifier goes missing, as on Linux, where it says that the modifier is up even
 *   while its other side is held.
 */
internal class BrowserHeldKeys(
    private val areKeyUpsMissingUnderMeta: Boolean,
    private val isEveryReleaseTold: Boolean,
    private val keyOf: (code: String) -> Key,
    private val onKeyPressed: (Key) -> Unit,
    private val onKeyReleased: (Key) -> Unit,
) {
    private val sides = HeldKeySides<String>()

    /** @param isModifierDown Whether the event says that the modifier is down, false for any other key. */
    fun onKeyDown(code: String, isModifierDown: (Key) -> Boolean) {
        val key = keyOf(code)
        releaseMissed(key, isModifierDown)
        if (key != Key.Unknown && sides.press(key, code)) onKeyPressed(key)
    }

    /** @param isModifierDown Whether the event says that the modifier is down, false for any other key. */
    fun onKeyUp(code: String, isModifierDown: (Key) -> Boolean) {
        val key = keyOf(code)
        releaseMissed(key, isModifierDown)
        if (key in sides && sides.release(key, code, isEveryReleaseTold || isModifierDown(key))) onKeyReleased(key)
        if (key == Key.MetaLeft) releaseKeysMissedUnderMeta()
    }

    private fun releaseMissed(eventKey: Key, isModifierDown: (Key) -> Boolean) {
        val missedModifiers = sides.releaseMissed(eventKey, isModifierDown)
        missedModifiers.forEach(onKeyReleased)
        if (Key.MetaLeft in missedModifiers) releaseKeysMissedUnderMeta()
    }

    private fun releaseKeysMissedUnderMeta() {
        if (areKeyUpsMissingUnderMeta) sides.keys.filter { it !in MODIFIERS }.forEach(::release)
    }

    fun releaseAll() = sides.keys.forEach(::release)

    /** Forgets the held keys without reporting their release. */
    fun clear() = sides.clear()

    private fun release(key: Key) {
        if (sides.remove(key)) onKeyReleased(key)
    }

    private companion object {
        /** Reported as released even while a Meta key is held. */
        val MODIFIERS = setOf(Key.ShiftLeft, Key.CtrlLeft, Key.AltLeft, Key.MetaLeft)
    }
}

/**
 * Whether an event says that the modifier [key] is down, by the names the browser has for the modifiers. On Linux AltGr, which is
 * reported as the right Alt, sets AltGraph and not Alt.
 */
internal fun isModifierDown(key: Key, getModifierState: (name: String) -> Boolean) = when (key) {
    Key.ShiftLeft -> getModifierState("Shift")
    Key.CtrlLeft -> getModifierState("Control")
    Key.AltLeft -> getModifierState("Alt") || getModifierState("AltGraph")
    Key.MetaLeft -> getModifierState("Meta")
    else -> false
}
