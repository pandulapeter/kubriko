/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.audioPlayback.implementation

import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WithContextOrReleaseTest {

    private val released = mutableListOf<String>()

    @Test
    fun aResultThatReachesTheCallerIsNotReleased() = runTest {
        val result = withContextOrRelease(StandardTestDispatcher(testScheduler), release = { value: String -> released.add(value) }) { VALUE }

        assertEquals(VALUE, result)
        assertTrue(released.isEmpty())
    }

    @Test
    fun aResultDroppedByCancellationIsReleased() = runTest {
        lateinit var job: Job
        var hasReachedTheCaller = false
        job = launch {
            withContextOrRelease(StandardTestDispatcher(testScheduler), release = { value: String -> released.add(value) }) {
                job.cancel()
                VALUE
            }
            hasReachedTheCaller = true
        }
        job.join()

        assertFalse(hasReachedTheCaller)
        assertEquals(listOf(VALUE), released)
    }

    private companion object {
        const val VALUE = "value"
    }
}
