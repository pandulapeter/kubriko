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
import kotlin.test.assertNull

class RepeatedKeyFilterTest {
    private val events = mutableListOf<String>()
    private val filter = RepeatedKeyFilter(
        onKeyPressed = { events += "+${nameOf(it)}" },
        onKeyReleased = { events += "-${nameOf(it)}" },
    )

    private fun nameOf(key: Key) = if (key == Key.A) "A" else "B"

    @Test
    fun aKeyTappedAgainQuicklyIsPressedTwice() {
        filter.onKeyDown(Key.A, time = 0)
        filter.onKeyUp(Key.A, time = 40)
        filter.reportReleases(time = 60)
        filter.onKeyDown(Key.A, time = 100)

        assertEquals(listOf("+A", "-A", "+A"), events)
    }

    @Test
    fun aKeyTappedAgainIsPressedTwiceEvenIfTheReleaseWasNotReportedInTime() {
        filter.onKeyDown(Key.A, time = 0)
        filter.onKeyUp(Key.A, time = 40)
        filter.onKeyDown(Key.A, time = 100)

        assertEquals(listOf("+A", "-A", "+A"), events)
    }

    @Test
    fun aHeldKeyRepeatedAsReleasesAndPressesStaysPressed() {
        filter.onKeyDown(Key.A, time = 0)
        repeat(5) {
            val time = 500L + it * 50
            filter.onKeyUp(Key.A, time)
            filter.reportReleases(time + 1)
            filter.onKeyDown(Key.A, time + 1)
        }

        assertEquals(listOf("+A"), events)
        assertNull(filter.reportReleases(time = 10_000))
    }

    @Test
    fun everyReleaseIsReportedAtItsOwnTime() {
        filter.onKeyDown(Key.A, time = 0)
        filter.onKeyDown(Key.B, time = 0)
        filter.onKeyUp(Key.B, time = 100)
        filter.onKeyUp(Key.A, time = 110)

        assertEquals(5, filter.reportReleases(time = 115))
        assertEquals(10, filter.reportReleases(time = 120))
        assertEquals(listOf("+A", "+B", "-B"), events)
        assertNull(filter.reportReleases(time = 130))
        assertEquals(listOf("+A", "+B", "-B", "-A"), events)
    }
}
