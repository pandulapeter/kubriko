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

/**
 * Which of the keys reported as one [Key], such as the two Shifts, are held, so that it is only let go of with the last of them.
 *
 * A release can go missing: Windows and macOS tell of none of the two Shifts' until both are let go of. So whether an event says
 * that the modifier is down has the last word, both on its own release and, for a key that outlived one, on every later event.
 */
internal class HeldKeySides<Side> {
    private val sidesByKey = mutableMapOf<Key, MutableSet<Side>>()
    private val keysThatOutlivedARelease = mutableSetOf<Key>()
    val keys get() = sidesByKey.keys.toList()

    operator fun contains(key: Key) = key in sidesByKey

    /** Returns whether [side] was not held yet. */
    fun press(key: Key, side: Side) = sidesByKey.getOrPut(key) { mutableSetOf() }.add(side)

    /** Returns whether this lets go of [key]: not while another side of it is held, unless it [isStillDown] no more. */
    fun release(key: Key, side: Side, isStillDown: Boolean): Boolean {
        val sides = sidesByKey[key] ?: return true
        sides.remove(side)
        if (sides.isNotEmpty() && isStillDown) {
            keysThatOutlivedARelease.add(key)
            return false
        }
        return remove(key)
    }

    /** Lets go of the keys whose last release went missing and returns them. The event of [eventKey] itself says nothing of that key. */
    fun releaseMissed(eventKey: Key?, isDown: (Key) -> Boolean): List<Key> =
        if (keysThatOutlivedARelease.isEmpty()) emptyList() else keysThatOutlivedARelease.filter { it != eventKey && !isDown(it) }.onEach(::remove)

    /** Returns whether [key] was held. */
    fun remove(key: Key): Boolean {
        keysThatOutlivedARelease.remove(key)
        return sidesByKey.remove(key) != null
    }

    fun clear() {
        sidesByKey.clear()
        keysThatOutlivedARelease.clear()
    }
}
