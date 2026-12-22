/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.helpers

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class WorkSlicerTest {

    private val dispatcher = StandardTestDispatcher()
    private val scope = CoroutineScope(dispatcher)
    private var now = 0L
    private val events = mutableListOf<String>()

    @AfterTest
    fun tearDown() = scope.cancel()

    /** Takes one step per entry of [stepsInMilliseconds], while another coroutine waits for the thread. */
    private fun runSteps(vararg stepsInMilliseconds: Long) {
        val slicer = WorkSlicer(4.milliseconds) { now }
        scope.launch {
            stepsInMilliseconds.forEach { step ->
                now += step * 1_000_000
                events += "step"
                slicer.yieldIfDue()
            }
            events += "end"
        }
        scope.launch { events += "other" }
        dispatcher.scheduler.runCurrent()
    }

    @Test
    fun `work within the budget is not interrupted`() {
        runSteps(1, 1, 1)

        assertEquals(listOf("step", "step", "step", "end", "other"), events)
    }

    @Test
    fun `the thread is given back once the budget is spent`() {
        runSteps(3, 1, 1)

        assertEquals(listOf("step", "step", "other", "step", "end"), events)
    }

    @Test
    fun `the budget starts again after the thread was given back`() {
        val slicer = WorkSlicer(4.milliseconds) { now }
        scope.launch {
            now += 5_000_000
            slicer.yieldIfDue()
            scope.launch { events += "other" }
            now += 3_000_000
            slicer.yieldIfDue()
            events += "within"
            now += 1_000_000
            slicer.yieldIfDue()
            events += "past"
        }
        dispatcher.scheduler.runCurrent()

        assertEquals(listOf("within", "other", "past"), events)
    }
}
