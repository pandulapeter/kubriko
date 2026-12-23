/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gameTesting

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AllocationsTest {
    private var kept: Any? = null
    private var runCount = 0

    @Test
    fun anAllocationInAFewRunsOnlyDoesNotCount() {
        val warmUpRuns = 20_000
        val allocatedBytes = measureAllocatedBytesPerRun(warmUpRuns) {
            val run = runCount++ - warmUpRuns
            // Two runs, each in a stretch of its own, which leaves as many stretches again to the JVM's own one-off allocations.
            if (run == 10 || run == 1_000) kept = ByteArray(1_024)
        }

        assertEquals(0.0, allocatedBytes)
    }

    @Test
    fun anAllocationInEveryRunCounts() {
        val allocatedBytes = measureAllocatedBytesPerRun {
            kept = LongArray(4)
        }

        assertTrue(allocatedBytes >= 48.0, "A run allocated $allocatedBytes bytes.")
    }

    @Test
    fun anAllocationInEveryFewRunsCounts() {
        val allocatedBytes = measureAllocatedBytesPerRun {
            if (runCount++ % 10 == 0) kept = LongArray(4)
        }

        assertTrue(allocatedBytes >= 4.0, "A run allocated $allocatedBytes bytes.")
    }
}
