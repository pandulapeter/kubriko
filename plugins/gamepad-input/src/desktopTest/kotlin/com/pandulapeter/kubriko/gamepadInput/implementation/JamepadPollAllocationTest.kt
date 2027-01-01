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
import com.pandulapeter.kubriko.testFixtures.InterpretedAllocation
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.measureInterpretedAllocatedBytes
import java.lang.management.ManagementFactory
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertTrue

class JamepadPollAllocationTest {

    @Test
    fun aPollAllocatesNothingWithoutAGamepad() = assertAllocatesNothing(measureInterpretedAllocatedBytes(PollWithoutGamepad::class))

    @Test
    fun aPollThatReadsAGamepadAllocatesNothing() = assertAllocatesNothing(measureInterpretedAllocatedBytes(PollWithGamepad::class))

    /** What the JVM allocates once in a while is spread over the runs. */
    private fun assertAllocatesNothing(bytes: Double) = assertTrue(bytes < 1.0, "A poll allocates $bytes bytes.")

    object PollWithoutGamepad : InterpretedAllocation {
        override fun measure() = measurePoll(hasGamepad = false)
    }

    object PollWithGamepad : InterpretedAllocation {
        override fun measure() = measurePoll(hasGamepad = true)
    }

    private companion object {
        const val RUN_COUNT = 5_000

        /** The bytes allocated a poll by the thread that asks for it and the one that reads the gamepads. */
        fun measurePoll(hasGamepad: Boolean): Double {
            var pollingThreadId = 0L
            val updateCount = AtomicInteger()
            val controllerManager = FakeControllerManager {
                when (it) {
                    Call.INIT -> pollingThreadId = Thread.currentThread().threadId()
                    Call.UPDATE -> updateCount.incrementAndGet()
                    else -> Unit
                }
            }
            if (hasGamepad) controllerManager.controllers[0].connect()
            val handler = JamepadEventHandler(JamepadRuntime { controllerManager })
            handler.startListening(Array(4) { RawGamepadState() })
            // A request made while a poll runs is not another one.
            val poll = {
                val previousCount = updateCount.get()
                while (updateCount.get() == previousCount) handler.poll()
            }
            val callerBytes = measureAllocatedBytesPerRun(warmUpRuns = 2_000, measuredRuns = 2_000, block = poll)
            val threadMXBean = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
            val previousBytes = threadMXBean.getThreadAllocatedBytes(pollingThreadId)
            repeat(RUN_COUNT) { poll() }
            val pollingThreadBytes = (threadMXBean.getThreadAllocatedBytes(pollingThreadId) - previousBytes).toDouble() / RUN_COUNT
            handler.stopListening()
            return callerBytes + pollingThreadBytes
        }
    }
}
