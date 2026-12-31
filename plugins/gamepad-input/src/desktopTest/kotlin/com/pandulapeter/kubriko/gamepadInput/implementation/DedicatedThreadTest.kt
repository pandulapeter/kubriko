/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gamepadInput.implementation

import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DedicatedThreadTest {

    private val dedicatedThread = DedicatedThread("Test")

    @Test
    fun everyTaskRunsOnTheSameThreadBeforeItsCallerGoesOn() {
        val threads = ConcurrentHashMap.newKeySet<Thread>()
        var count = 0
        val callers = List(4) {
            thread {
                repeat(5_000) {
                    var hasRun = false
                    dedicatedThread.runAndWait {
                        threads += Thread.currentThread()
                        count++
                        hasRun = true
                    }
                    if (!hasRun) throw AssertionError("The caller went on before its task had run.")
                }
            }
        }
        callers.forEach { it.join() }

        assertEquals(20_000, count)
        assertEquals(1, threads.size)
        assertNotEquals(Thread.currentThread(), threads.single())
    }

    @Test
    fun aFailureIsTheCallersAndTheNextTaskRuns() {
        assertFailsWith<IllegalStateException> { dedicatedThread.runAndWait { error("Failed") } }
        var hasRun = false
        dedicatedThread.runAndWait { hasRun = true }

        assertTrue(hasRun)
    }

    @Test
    fun anInterruptedCallerWaitsAndStaysInterrupted() {
        var hasRun = false
        Thread.currentThread().interrupt()
        dedicatedThread.runAndWait {
            Thread.sleep(20)
            hasRun = true
        }

        assertTrue(Thread.interrupted())
        assertTrue(hasRun)
    }
}
