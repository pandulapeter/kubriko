/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AppQuitTest {
    private val events = mutableListOf<String>()

    @Test
    fun aRequestShutsDownAndThenExits() = runTest {
        val isShutDown = CompletableDeferred<Unit>()
        val quit = quit(shutdown = { isShutDown.await() })
        quit.request()
        runCurrent()
        assertTrue(quit.isQuitting.value)
        assertEquals(emptyList(), events)
        isShutDown.complete(Unit)
        runCurrent()
        assertEquals(listOf("exit"), events)
    }

    @Test
    fun aSecondRequestWhileQuittingShutsDownOnlyOnce() = runTest {
        val isShutDown = CompletableDeferred<Unit>()
        val quit = quit(
            shutdown = {
                events += "shutdown"
                isShutDown.await()
            },
        )
        quit.request()
        runCurrent()
        quit.request()
        isShutDown.complete(Unit)
        runCurrent()
        assertEquals(listOf("shutdown", "exit"), events)
    }

    @Test
    fun aProjectThatIsKeptOpenKeepsTheAppRunning() = runTest {
        var proceed: (() -> Unit)? = null
        val quit = quit(leaving = { proceed = it }, shutdown = { events += "shutdown" })
        quit.request()
        runCurrent()
        assertFalse(quit.isQuitting.value)
        assertEquals(emptyList(), events)
        requireNotNull(proceed)()
        runCurrent()
        assertEquals(listOf("shutdown", "exit"), events)
    }

    @Test
    fun aShutdownThatThrowsStillExits() = runTest {
        val quit = AppQuit(
            scope = CoroutineScope(StandardTestDispatcher(testScheduler) + CoroutineExceptionHandler { _, _ -> }),
            leaving = { it() },
            shutdown = { throw IllegalStateException("Broken.") },
            exit = { events += "exit" },
        )
        quit.request()
        runCurrent()
        assertEquals(listOf("exit"), events)
    }

    @Test
    fun aSystemQuitIsAnsweredOnlyAfterTheShutdown() = runTest {
        val isShutDown = CompletableDeferred<Unit>()
        val quit = quit(shutdown = { isShutDown.await() })
        quit.request(RecordingAnswer())
        runCurrent()
        assertTrue(quit.isQuitting.value)
        assertEquals(emptyList(), events)
        isShutDown.complete(Unit)
        runCurrent()
        assertEquals(listOf("proceed"), events)
    }

    @Test
    fun aSystemQuitIsAnsweredAfterAShutdownThatThrows() = runTest {
        val quit = AppQuit(
            scope = CoroutineScope(StandardTestDispatcher(testScheduler) + CoroutineExceptionHandler { _, _ -> }),
            leaving = { it() },
            shutdown = { throw IllegalStateException("Broken.") },
            exit = { events += "exit" },
        )
        quit.request(RecordingAnswer())
        runCurrent()
        assertEquals(listOf("proceed"), events)
    }

    @Test
    fun aSystemQuitThatHasToAskIsCancelledAtOnce() = runTest {
        var proceed: (() -> Unit)? = null
        val quit = quit(leaving = { proceed = it }, shutdown = { events += "shutdown" })
        quit.request(RecordingAnswer())
        assertEquals(listOf("cancel"), events)
        assertFalse(quit.isQuitting.value)
        requireNotNull(proceed)()
        runCurrent()
        assertEquals(listOf("cancel", "shutdown", "exit"), events)
    }

    @Test
    fun aSystemQuitWhoseGuardThrowsIsCancelled() = runTest {
        val quit = quit(leaving = { throw IllegalStateException("Broken.") }, shutdown = { events += "shutdown" })
        assertFailsWith<IllegalStateException> { quit.request(RecordingAnswer()) }
        runCurrent()
        assertEquals(listOf("cancel"), events)
    }

    @Test
    fun aSecondSystemQuitWhileOneIsHeldAnswersOnce() = runTest {
        val isShutDown = CompletableDeferred<Unit>()
        val quit = quit(shutdown = { isShutDown.await() })
        val answer = RecordingAnswer()
        quit.request(answer)
        runCurrent()
        quit.request(answer)
        runCurrent()
        assertEquals(emptyList(), events)
        isShutDown.complete(Unit)
        runCurrent()
        assertEquals(listOf("proceed"), events)
    }

    @Test
    fun aSystemQuitWhileTheWindowsCloseIsShuttingDownIsAnsweredAfterIt() = runTest {
        val isShutDown = CompletableDeferred<Unit>()
        val quit = quit(shutdown = { isShutDown.await() })
        quit.request()
        runCurrent()
        quit.request(RecordingAnswer())
        isShutDown.complete(Unit)
        runCurrent()
        assertEquals(listOf("proceed"), events)
    }

    private inner class RecordingAnswer : SystemQuitAnswer {
        override fun proceed() {
            events += "proceed"
        }

        override fun cancel() {
            events += "cancel"
        }
    }

    private fun TestScope.quit(
        leaving: (proceed: () -> Unit) -> Unit = { it() },
        shutdown: suspend () -> Unit,
    ) = AppQuit(scope = backgroundScope, leaving = leaving, shutdown = shutdown, exit = { events += "exit" })
}
