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
 * Tells a key that is held from one that is tapped again, for input sources that repeat a held key by reporting it as released and
 * pressed again at the same moment. Only a release that isn't followed by a press right away is one.
 *
 * Every time is in milliseconds, on the same clock.
 */
internal class RepeatedKeyFilter(
    private val onKeyPressed: (Key) -> Unit,
    private val onKeyReleased: (Key) -> Unit,
) {
    private val releaseTimes = LinkedHashMap<Key, Long>()

    fun onKeyDown(key: Key, time: Long) {
        val releaseTime = releaseTimes.remove(key)
        if (releaseTime != null) {
            if (time - releaseTime < LONGEST_GAP_OF_A_REPEAT_IN_MILLISECONDS) return
            onKeyReleased(key)
        }
        onKeyPressed(key)
    }

    fun onKeyUp(key: Key, time: Long) {
        releaseTimes[key] = time
    }

    /** Reports the releases that are certain by [time], and returns how long it takes until the next one is, or null if there is none. */
    fun reportReleases(time: Long): Long? {
        while (true) {
            val (key, releaseTime) = releaseTimes.entries.minByOrNull { it.value } ?: return null
            val timeLeft = releaseTime + LONGEST_GAP_OF_A_REPEAT_IN_MILLISECONDS - time
            if (timeLeft > 0) return timeLeft
            releaseTimes.remove(key)
            onKeyReleased(key)
        }
    }

    private companion object {
        /** Far less than a finger needs to press a key again. */
        const val LONGEST_GAP_OF_A_REPEAT_IN_MILLISECONDS = 20L
    }
}
