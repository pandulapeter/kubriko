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

import java.lang.management.ManagementFactory

/**
 * Returns the number of bytes the calling thread allocates per run of [block], measured over [measuredRuns] runs after
 * [warmUpRuns] runs that give the JIT time to compile [block] (interpreted code allocates boxes that compiled code
 * doesn't), so a test can hold code that runs every frame to allocating nothing. The measured runs are split into nine
 * stretches, and the result is the median of their averages: code that allocates every run, or every few runs, does so
 * in every stretch, while the JVM's own one-off allocations on the thread (Strings it makes once while linking code it
 * has just compiled) land in a few at most and don't count. Only what [block] allocates on the calling thread is counted.
 * Fails the test if the JVM can't measure allocation per thread.
 */
fun measureAllocatedBytesPerRun(
    warmUpRuns: Int = 20_000,
    measuredRuns: Int = 2_000,
    block: () -> Unit,
): Double {
    val threadMXBean = ManagementFactory.getThreadMXBean() as? com.sun.management.ThreadMXBean
    if (threadMXBean == null || !threadMXBean.isThreadAllocatedMemorySupported) {
        throw AssertionError("This JVM can't measure how much a thread allocates.")
    }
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
