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

import com.pandulapeter.kubriko.gamepadInput.implementation.FakeControllerManager.Call
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JamepadEventHandlerTest {

    private val gamepads = Array(4) { RawGamepadState() }

    /** SDL only hears of new gamepads on the thread that initialized it, while the game ticks on any and is polled on others. */
    @Test
    fun theGamepadsAreReadOnTheThreadThatInitializedThem() {
        val callingThreads = ConcurrentHashMap.newKeySet<Thread>()
        val calls = ConcurrentHashMap<Call, AtomicInteger>()
        val updateCount = { calls[Call.UPDATE]?.get() ?: 0 }
        val runtime = JamepadRuntime {
            FakeControllerManager {
                callingThreads += Thread.currentThread()
                calls.computeIfAbsent(it) { AtomicInteger() }.incrementAndGet()
            }
        }
        val handlers = List(2) { JamepadEventHandler(runtime) }
        val pollAndWait = { handler: JamepadEventHandler ->
            val previousCount = updateCount()
            handler.poll()
            awaitCondition { updateCount() > previousCount }
            handler.onFocusLost()
        }

        handlers.forEach { it.startListening(gamepads) }
        handlers.forEach { handler ->
            pollAndWait(handler)
            thread { pollAndWait(handler) }.join()
        }
        handlers[0].stopListening()
        handlers[0].poll()
        assertEquals(null, calls[Call.QUIT])
        thread { handlers[1].stopListening() }.join()

        assertEquals(1, calls[Call.INIT]?.get())
        assertEquals(4, updateCount())
        assertEquals(1, calls[Call.QUIT]?.get())
        assertEquals(1, callingThreads.size, "Used on $callingThreads.")
    }

    @Test
    fun aTickGoesOnWhileAPollTakesLong() = withPollThatTakesLong { handler, hasFinished ->
        handler.poll()
        assertEquals(1, hasFinished.count, "Waited for a poll with no gamepad connected.")

        gamepads[0].isConnected = true
        repeat(3) { handler.poll() }
        assertEquals(1, hasFinished.count, "Waited for all of a long poll with a gamepad connected.")
    }

    /** The manager then releases the inputs, which a poll that began before would otherwise write again. */
    @Test
    fun losingTheFocusWaitsForTheRunningPoll() = withPollThatTakesLong(milliseconds = 50) { handler, hasFinished ->
        handler.poll()
        handler.onFocusLost()

        assertEquals(0, hasFinished.count)
    }

    private fun withPollThatTakesLong(milliseconds: Long = 5_000, test: (JamepadEventHandler, CountDownLatch) -> Unit) {
        val hasFinished = CountDownLatch(1)
        val isOver = CountDownLatch(1)
        val handler = JamepadEventHandler(
            JamepadRuntime {
                FakeControllerManager {
                    if (it == Call.UPDATE) {
                        isOver.await(milliseconds, TimeUnit.MILLISECONDS)
                        hasFinished.countDown()
                    }
                }
            },
        )
        handler.startListening(gamepads)
        try {
            test(handler, hasFinished)
        } finally {
            isOver.countDown()
            handler.stopListening()
        }
        assertTrue(gamepads.none { it.isConnected })
    }
}
