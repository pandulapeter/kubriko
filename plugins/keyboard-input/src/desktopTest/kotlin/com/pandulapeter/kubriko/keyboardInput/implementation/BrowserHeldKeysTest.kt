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
import kotlin.test.assertTrue

class BrowserHeldKeysTest {
    private val events = mutableListOf<String>()

    private fun newHeldKeys(areKeyUpsMissingUnderMeta: Boolean, isEveryReleaseTold: Boolean = false) = BrowserHeldKeys(
        areKeyUpsMissingUnderMeta = areKeyUpsMissingUnderMeta,
        isEveryReleaseTold = isEveryReleaseTold,
        keyOf = { KEYS[it] ?: Key.Unknown },
        onKeyPressed = { events.add("+${nameOf(it)}") },
        onKeyReleased = { events.add("-${nameOf(it)}") },
    )

    /** The modifiers the event of the next key says are down. */
    private var modifiersDown = emptySet<Key>()

    private fun BrowserHeldKeys.down(code: String) = onKeyDown(code) { it in modifiersDown }

    private fun BrowserHeldKeys.up(code: String) = onKeyUp(code) { it in modifiersDown }

    private fun nameOf(key: Key) = KEYS.entries.first { it.value == key }.key

    @Test
    fun repeatedAndUnknownKeysAreNotReported() {
        val keys = newHeldKeys(areKeyUpsMissingUnderMeta = true)

        repeat(3) { keys.down("KeyA") }
        keys.down("Mystery")
        keys.up("KeyA")
        keys.up("KeyA")

        assertEquals(listOf("+KeyA", "-KeyA"), events)
    }

    @Test
    fun keysWhoseReleaseWentMissingUnderMetaAreReleasedWithIt() {
        val keys = newHeldKeys(areKeyUpsMissingUnderMeta = true)
        listOf("ShiftLeft", "MetaLeft", "KeyA").forEach { keys.down(it) }

        keys.up("MetaLeft")
        assertEquals(listOf("+ShiftLeft", "+MetaLeft", "+KeyA", "-MetaLeft", "-KeyA"), events)

        events.clear()
        keys.down("KeyA")
        assertEquals(listOf("+KeyA"), events)
    }

    @Test
    fun otherKeysStayHeldPastMetaWhereEveryReleaseIsReported() {
        val keys = newHeldKeys(areKeyUpsMissingUnderMeta = false)
        listOf("KeyA", "MetaLeft").forEach { keys.down(it) }

        keys.up("MetaLeft")

        assertEquals(listOf("+KeyA", "+MetaLeft", "-MetaLeft"), events)
    }

    @Test
    fun releasingAllReportsEveryHeldKeyOnce() {
        val keys = newHeldKeys(areKeyUpsMissingUnderMeta = true)
        listOf("KeyA", "ShiftLeft").forEach { keys.down(it) }

        repeat(2) { keys.releaseAll() }

        assertEquals(listOf("+KeyA", "+ShiftLeft", "-KeyA", "-ShiftLeft"), events)
    }

    @Test
    fun aModifierHeldOnBothSidesIsReleasedWithTheLastOne() {
        val keys = newHeldKeys(areKeyUpsMissingUnderMeta = false)
        listOf("ShiftLeft", "ShiftRight").forEach { keys.down(it) }

        modifiersDown = setOf(Key.ShiftLeft)
        keys.up("ShiftRight")
        assertTrue("-ShiftLeft" !in events, "$events")

        modifiersDown = emptySet()
        keys.up("ShiftLeft")
        assertEquals(1, events.count { it == "-ShiftLeft" }, "$events")
    }

    /** Chrome on Linux says of every release that the modifier is up. */
    @Test
    fun whereEveryReleaseArrivesTheSidesAreCounted() {
        val keys = newHeldKeys(areKeyUpsMissingUnderMeta = false, isEveryReleaseTold = true)
        listOf("ShiftLeft", "ShiftRight").forEach { keys.down(it) }

        keys.up("ShiftRight")
        assertTrue("-ShiftLeft" !in events, "$events")

        keys.up("ShiftLeft")
        assertEquals("-ShiftLeft", events.last())
    }

    /** As Safari does on macOS, which tells the release of the first Shift as another press. */
    @Test
    fun aModifierIsReleasedOnceTheBrowserSaysItIsUp() {
        val keys = newHeldKeys(areKeyUpsMissingUnderMeta = true)
        modifiersDown = setOf(Key.ShiftLeft)
        listOf("ShiftLeft", "ShiftRight", "ShiftRight").forEach { keys.down(it) }

        modifiersDown = emptySet()
        keys.up("ShiftLeft")

        assertEquals("-ShiftLeft", events.last())
    }

    @Test
    fun aModifierWhoseLastReleaseWentMissingIsReleasedByTheNextKey() {
        val keys = newHeldKeys(areKeyUpsMissingUnderMeta = false)
        listOf("ShiftLeft", "ShiftRight").forEach { keys.down(it) }
        modifiersDown = setOf(Key.ShiftLeft)
        keys.up("ShiftRight")

        modifiersDown = emptySet()
        keys.down("KeyA")

        assertEquals(listOf("-ShiftLeft", "+KeyA"), events.takeLast(2))
    }

    @Test
    fun keysWhoseReleaseWentMissingUnderMetaAreReleasedWithAMetaWhoseOwnWentMissing() {
        val keys = newHeldKeys(areKeyUpsMissingUnderMeta = true)
        modifiersDown = setOf(Key.MetaLeft)
        listOf("MetaLeft", "MetaRight").forEach { keys.down(it) }
        keys.up("MetaRight")
        keys.down("KeyA")

        modifiersDown = setOf(Key.ShiftLeft)
        keys.down("ShiftLeft")

        assertEquals(listOf("-MetaLeft", "-KeyA", "+ShiftLeft"), events.takeLast(3))
    }

    private companion object {
        val KEYS = mapOf("KeyA" to Key.A, "ShiftLeft" to Key.ShiftLeft, "ShiftRight" to Key.ShiftLeft, "MetaLeft" to Key.MetaLeft, "MetaRight" to Key.MetaLeft)
    }
}
