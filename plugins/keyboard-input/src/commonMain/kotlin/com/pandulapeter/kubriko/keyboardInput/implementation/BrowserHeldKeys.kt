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
 */
internal class BrowserHeldKeys(
    private val areKeyUpsMissingUnderMeta: Boolean,
    private val keyOf: (code: String) -> Key,
    private val onKeyPressed: (Key) -> Unit,
    private val onKeyReleased: (Key) -> Unit,
) {
    private val codes = mutableSetOf<String>()

    fun onKeyDown(code: String) {
        val key = keyOf(code)
        if (key != Key.Unknown && codes.add(code)) onKeyPressed(key)
    }

    fun onKeyUp(code: String) {
        release(code)
        if (areKeyUpsMissingUnderMeta && code in META_CODES) {
            codes.filter { it !in MODIFIER_CODES }.forEach(::release)
        }
    }

    fun releaseAll() = codes.toList().forEach(::release)

    /** Forgets the held keys without reporting their release. */
    fun clear() = codes.clear()

    private fun release(code: String) {
        if (codes.remove(code)) onKeyReleased(keyOf(code))
    }

    private companion object {
        val META_CODES = setOf("MetaLeft", "MetaRight")

        /** Reported as released even while a Meta key is held. */
        val MODIFIER_CODES = META_CODES + setOf("ShiftLeft", "ShiftRight", "ControlLeft", "ControlRight", "AltLeft", "AltRight")
    }
}
