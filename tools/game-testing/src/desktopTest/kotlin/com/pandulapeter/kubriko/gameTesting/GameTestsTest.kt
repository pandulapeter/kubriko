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

import com.pandulapeter.kubriko.manager.Manager
import java.awt.EventQueue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

class GameTestsTest {

    @Test
    fun aGameStuckInALoopFailsAfterTheTimeoutShowingWhereItWas() {
        val failure = assertFailsWith<AssertionError> {
            gameTest(timeoutInMilliseconds = 200) {
                while (true) {
                    advanceFrames()
                }
            }
        }

        assertTrue("200 ms" in failure.message.orEmpty(), failure.message)
        assertTrue(failure.stackTrace.any { it.methodName == "advanceFrames" }, failure.stackTrace.joinToString("\n"))
    }

    @Test
    fun whatTheTestThrowsIsThrownToIt() {
        val thrown = IllegalStateException("Expected.")

        val failure = assertFailsWith<IllegalStateException> { gameTest { throw thrown } }

        assertSame(thrown, failure)
    }

    @Test
    fun theGameIsDisposedOnceTheTestEnds() {
        val resource = Resource()

        gameTest { add(resource) }

        assertTrue(resource.isDisposed)
    }

    @Test
    fun theGameIsDisposedWhenTheTestFails() {
        val resource = Resource()

        assertFailsWith<AssertionError> {
            gameTest {
                add(resource)
                throw AssertionError("Expected.")
            }
        }

        assertTrue(resource.isDisposed)
    }

    @Test
    fun aDisposalThatThrowsFailsTheTest() {
        val failure = assertFailsWith<IllegalStateException> { gameTest(ThrowingManager()) { } }

        assertEquals("Disposal failed.", failure.message)
    }

    @Test
    fun aDisposalThatThrowsAfterAFailureIsSuppressedByIt() {
        val failure = assertFailsWith<AssertionError> { gameTest(ThrowingManager()) { throw AssertionError("Expected.") } }

        assertEquals(listOf("Disposal failed."), failure.suppressed.map { it.message })
    }

    @Test
    fun aGameTestCantRunOnTheEventDispatchThread() {
        var failure: Throwable? = null

        EventQueue.invokeAndWait { failure = runCatching { gameTest { } }.exceptionOrNull() }

        assertTrue(failure is IllegalStateException, failure.toString())
    }

    @Test
    fun aFrameHasToLastSomeTime() {
        assertFailsWith<IllegalArgumentException> { gameTest(frameDurationInMilliseconds = 0) { } }
    }

    @Test
    fun theTestRunsOnAThreadOfItsOwn() {
        var threadName = ""

        gameTest { threadName = Thread.currentThread().name }

        assertEquals("Kubriko game test", threadName)
    }

    private class ThrowingManager : Manager() {
        override fun onDispose() = throw IllegalStateException("Disposal failed.")
    }
}
