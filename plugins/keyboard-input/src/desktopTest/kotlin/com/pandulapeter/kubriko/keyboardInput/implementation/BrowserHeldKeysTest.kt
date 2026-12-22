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
import kotlin.test.Test
import kotlin.test.assertEquals

class BrowserHeldKeysTest {
    private val events = mutableListOf<String>()

    private fun newHeldKeys(areKeyUpsMissingUnderMeta: Boolean) = BrowserHeldKeys(
        areKeyUpsMissingUnderMeta = areKeyUpsMissingUnderMeta,
        keyOf = { KEYS[it] ?: Key.Unknown },
        onKeyPressed = { events.add("+${nameOf(it)}") },
        onKeyReleased = { events.add("-${nameOf(it)}") },
    )

    private fun nameOf(key: Key) = KEYS.entries.first { it.value == key }.key

    @Test
    fun repeatedAndUnknownKeysAreNotReported() {
        val keys = newHeldKeys(areKeyUpsMissingUnderMeta = true)

        repeat(3) { keys.onKeyDown("KeyA") }
        keys.onKeyDown("Mystery")
        keys.onKeyUp("KeyA")
        keys.onKeyUp("KeyA")

        assertEquals(listOf("+KeyA", "-KeyA"), events)
    }

    @Test
    fun keysWhoseReleaseWentMissingUnderMetaAreReleasedWithIt() {
        val keys = newHeldKeys(areKeyUpsMissingUnderMeta = true)
        listOf("ShiftLeft", "MetaLeft", "KeyA").forEach(keys::onKeyDown)

        keys.onKeyUp("MetaLeft")
        assertEquals(listOf("+ShiftLeft", "+MetaLeft", "+KeyA", "-MetaLeft", "-KeyA"), events)

        events.clear()
        keys.onKeyDown("KeyA")
        assertEquals(listOf("+KeyA"), events)
    }

    @Test
    fun otherKeysStayHeldPastMetaWhereEveryReleaseIsReported() {
        val keys = newHeldKeys(areKeyUpsMissingUnderMeta = false)
        listOf("KeyA", "MetaLeft").forEach(keys::onKeyDown)

        keys.onKeyUp("MetaLeft")

        assertEquals(listOf("+KeyA", "+MetaLeft", "-MetaLeft"), events)
    }

    @Test
    fun releasingAllReportsEveryHeldKeyOnce() {
        val keys = newHeldKeys(areKeyUpsMissingUnderMeta = true)
        listOf("KeyA", "ShiftLeft").forEach(keys::onKeyDown)

        repeat(2) { keys.releaseAll() }

        assertEquals(listOf("+KeyA", "+ShiftLeft", "-KeyA", "-ShiftLeft"), events)
    }

    private companion object {
        val KEYS = mapOf("KeyA" to Key.A, "ShiftLeft" to Key.ShiftLeft, "MetaLeft" to Key.MetaLeft)
    }
}
