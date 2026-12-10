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
import java.io.File
import java.lang.management.ManagementFactory
import kotlin.reflect.KClass
import kotlin.test.fail

/**
 * A measurement [measureInterpretedAllocatedBytes] runs in a JVM of its own: an `object`, whose [measure] sets up what
 * it is about and returns what [measureAllocatedBytesPerRun] says a run of it allocates.
 */
fun interface InterpretedAllocation {
    /**
     * Sets up what is measured and returns the bytes a run of it allocates.
     */
    fun measure(): Double
}

/**
 * Returns what [allocation] measures in a JVM that only interprets (`-Xint`), on this test's classpath: what the
 * bytecode allocates, with nothing hidden by the JIT's escape analysis, which Android's and the web's runtimes don't do
 * and a busy JVM applies late or not at all. Skips the test if the JVM can't measure allocation per thread.
 */
fun measureInterpretedAllocatedBytes(allocation: KClass<out InterpretedAllocation>): Double {
    val threadMXBean = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
    Assume.assumeTrue(threadMXBean.isThreadAllocatedMemorySupported)
    val process = ProcessBuilder(
        File(System.getProperty("java.home"), "bin/java").path,
        "-Xint",
        "-cp",
        System.getProperty("java.class.path"),
        InterpretedAllocationRunner::class.java.name,
        allocation.java.name,
    ).redirectErrorStream(true).start()
    val output = process.inputStream.bufferedReader().readText()
    if (process.waitFor() != 0) fail(output)
    return output.lines().first { it.startsWith(InterpretedAllocationRunner.RESULT) }
        .removePrefix(InterpretedAllocationRunner.RESULT)
        .toDouble()
}

/**
 * A 16 ms tick of an instance with only the default Managers and no actors: what a tick costs before any plugin or game
 * adds to it, for a [measureInterpretedAllocatedBytes] comparison.
 */
object BareEngineTick : InterpretedAllocation {
    override fun measure() = newManualKubriko().use { kubriko ->
        measureAllocatedBytesPerRun(warmUpRuns = 2_000, measuredRuns = 2_000) { kubriko.tick() }
    }
}

/**
 * The entry point of the JVM [measureInterpretedAllocatedBytes] starts.
 */
object InterpretedAllocationRunner {
    internal const val RESULT = "Allocated bytes per run: "

    @JvmStatic
    fun main(arguments: Array<String>) {
        val allocation = Class.forName(arguments[0]).getField("INSTANCE").get(null) as InterpretedAllocation
        println("$RESULT${allocation.measure()}")
        // Whatever the measurement left running (a Kubriko instance's dispatchers) must not keep the JVM alive.
        System.exit(0)
    }
}
