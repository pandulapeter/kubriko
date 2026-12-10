/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.testFixtures

import org.junit.Assume
import java.lang.management.ManagementFactory

/**
 * Returns the number of bytes the calling thread allocates per run of [block], measured over [measuredRuns] runs after
 * [warmUpRuns] runs that give the JIT time to compile [block] (interpreted code allocates boxes that compiled code does
 * not): the median of the averages of nine stretches of the measured runs, so the JVM's own one-off allocations on the
 * thread (Strings it makes once while linking code it has just compiled) don't count, while code that allocates every
 * run or every few runs does so in every stretch. Skips the test if the JVM cannot measure per-thread allocation.
 *
 * The result is an upper-bound check that only makes sense for work done on the calling thread.
 */
fun measureAllocatedBytesPerRun(
    warmUpRuns: Int = 20_000,
    measuredRuns: Int = 2_000,
    block: () -> Unit,
): Double {
    val threadMXBean = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
    Assume.assumeTrue(threadMXBean.isThreadAllocatedMemorySupported)
    threadMXBean.isThreadAllocatedMemoryEnabled = true
    repeat(warmUpRuns) { block() }
    val threadId = Thread.currentThread().threadId()
    val stretchCount = measuredRuns.coerceIn(1, STRETCH_COUNT)
    val bytesPerRunOfStretches = DoubleArray(stretchCount)
    var runsLeft = measuredRuns
    for (stretch in 0 until stretchCount) {
        val runs = runsLeft / (stretchCount - stretch)
        val allocatedBytesBefore = threadMXBean.getThreadAllocatedBytes(threadId)
        repeat(runs) { block() }
        val allocatedBytesAfter = threadMXBean.getThreadAllocatedBytes(threadId)
        bytesPerRunOfStretches[stretch] = (allocatedBytesAfter - allocatedBytesBefore).toDouble() / runs
        runsLeft -= runs
    }
    bytesPerRunOfStretches.sort()
    return bytesPerRunOfStretches[stretchCount / 2]
}

private const val STRETCH_COUNT = 9
