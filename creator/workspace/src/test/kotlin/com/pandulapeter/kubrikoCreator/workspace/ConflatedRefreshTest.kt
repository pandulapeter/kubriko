/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.foundation.unexpectedProblemHandler
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ConflatedRefreshTest {
    private val problems = mutableListOf<Throwable>()

    private fun TestScope.refreshScope() = CoroutineScope(backgroundScope.coroutineContext + Job() + StandardTestDispatcher(testScheduler) + unexpectedProblemHandler(problems::add))

    @Test
    fun requestsDuringARunRunOnceMoreAfterIt() = runTest {
        var file = "first"
        val read = mutableListOf<String>()
        val firstRun = CompletableDeferred<Unit>()
        val refresh = ConflatedRefresh(refreshScope()) {
            read += file
            firstRun.await()
        }
        refresh.request()
        runCurrent()
        file = "second"
        refresh.request()
        file = "third"
        refresh.request()
        runCurrent()
        assertEquals(listOf("first"), read)
        firstRun.complete(Unit)
        runCurrent()
        assertEquals(listOf("first", "third"), read)
    }

    @Test
    fun runsNeverOverlap() = runTest {
        var running = 0
        val runningAtStart = mutableListOf<Int>()
        val gates = List(2) { CompletableDeferred<Unit>() }
        val refresh = ConflatedRefresh(refreshScope()) {
            runningAtStart += running++
            gates[runningAtStart.lastIndex].await()
            running--
        }
        gates.forEach { _ ->
            refresh.request()
            runCurrent()
        }
        gates.forEach {
            it.complete(Unit)
            runCurrent()
        }
        assertEquals(listOf(0, 0), runningAtStart)
    }

    @Test
    fun aFailingRunDoesNotEndTheLoop() = runTest {
        var runCount = 0
        val refresh = ConflatedRefresh(refreshScope()) { if (++runCount == 1) error("broken") }
        repeat(2) {
            refresh.request()
            runCurrent()
        }
        assertEquals(2, runCount)
        assertEquals(listOf<String?>("broken"), problems.map { it.message })
    }

    @Test
    fun nothingRunsOnceTheScopeIsCancelled() = runTest {
        var runCount = 0
        val scope = refreshScope()
        val refresh = ConflatedRefresh(scope) { runCount++ }
        runCurrent()
        refresh.request()
        scope.cancel()
        runCurrent()
        assertEquals(0, runCount)
        assertEquals(emptyList(), problems)
    }
}
