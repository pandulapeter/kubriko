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

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BackgroundPassTest {

    /** Sums the numbers captured on submission into [result], waiting for [gate] while it is set. */
    private class SumPass : BackgroundPass() {
        private var captured = IntArray(0)
        var result = 0
        var runs = 0
        var gate: CompletableDeferred<Unit>? = null
        var failure: Exception? = null

        fun submit(numbers: IntArray) {
            if (isBusy) return
            captured = numbers.copyOf()
            submit()
        }

        override suspend fun run() {
            runs++
            gate?.await()
            failure?.let { throw it }
            result = captured.sum()
        }
    }

    private val dispatcher = StandardTestDispatcher()
    private val reportedFailures = mutableListOf<Throwable>()
    private val scope = CoroutineScope(dispatcher + SupervisorJob() + CoroutineExceptionHandler { _, exception -> reportedFailures += exception })
    private val pass = SumPass().also { it.start(scope, dispatcher) }

    @AfterTest
    fun tearDown() = scope.cancel()

    @Test
    fun `a submitted pass is collected once it has run`() {
        pass.submit(intArrayOf(1, 2, 3))
        assertTrue(pass.isBusy)
        assertFalse(pass.collect())

        dispatcher.scheduler.runCurrent()

        assertTrue(pass.collect())
        assertEquals(6, pass.result)
        assertFalse(pass.isBusy)
        assertFalse(pass.collect())
    }

    @Test
    fun `a submitted pass gives the thread back before it starts`() {
        dispatcher.scheduler.runCurrent()
        pass.submit(intArrayOf(1))
        assertEquals(0, pass.runs)
        var runsSeenByTheNextTask = -1
        scope.launch { runsSeenByTheNextTask = pass.runs }

        dispatcher.scheduler.runCurrent()

        assertEquals(0, runsSeenByTheNextTask)
        assertEquals(1, pass.runs)
    }

    @Test
    fun `a pass that is cancelled from within frees the worker for the next`() {
        pass.failure = CancellationException("Too long")
        pass.submit(intArrayOf(1))
        dispatcher.scheduler.runCurrent()
        assertFalse(pass.collect())
        assertFalse(pass.isBusy)
        assertEquals(1, reportedFailures.size)

        pass.failure = null
        pass.submit(intArrayOf(2))
        dispatcher.scheduler.runCurrent()

        assertTrue(pass.collect())
        assertEquals(2, pass.result)
    }

    @Test
    fun `nothing is submitted while a pass is in flight`() {
        val gate = CompletableDeferred<Unit>()
        pass.gate = gate
        pass.submit(intArrayOf(1))
        dispatcher.scheduler.runCurrent()

        pass.submit(intArrayOf(100))
        gate.complete(Unit)
        dispatcher.scheduler.runCurrent()

        assertTrue(pass.collect())
        assertEquals(1, pass.result)
        assertEquals(1, pass.runs)
    }

    @Test
    fun `an abandoned pass is dropped on arrival and frees the worker`() {
        pass.submit(intArrayOf(1, 2))
        pass.abandon()
        dispatcher.scheduler.runCurrent()

        assertFalse(pass.collect())
        assertFalse(pass.isBusy)
        pass.submit(intArrayOf(5))
        dispatcher.scheduler.runCurrent()
        assertTrue(pass.collect())
        assertEquals(5, pass.result)
    }

    @Test
    fun `a failing pass is dropped, reported, and leaves the worker running`() {
        val failure = IllegalStateException("Bad snapshot")
        pass.failure = failure
        pass.submit(intArrayOf(1))
        dispatcher.scheduler.runCurrent()

        assertFalse(pass.collect())
        assertFalse(pass.isBusy)
        assertEquals(listOf<Throwable>(failure), reportedFailures)

        pass.failure = null
        pass.submit(intArrayOf(2, 3))
        dispatcher.scheduler.runCurrent()
        assertTrue(pass.collect())
        assertEquals(5, pass.result)
    }

    @Test
    fun `nothing runs before the worker is started`() {
        val unstarted = SumPass()
        unstarted.submit(intArrayOf(1))
        dispatcher.scheduler.runCurrent()

        assertFalse(unstarted.collect())
        assertEquals(0, unstarted.runs)
    }
}
