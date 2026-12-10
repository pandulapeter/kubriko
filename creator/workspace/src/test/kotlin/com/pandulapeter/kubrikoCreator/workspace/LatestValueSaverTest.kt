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

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class LatestValueSaverTest {
    private val written = mutableListOf<String>()

    private fun TestScope.saver(beforeFirstWrite: suspend () -> Unit = {}) = StandardTestDispatcher(testScheduler).let { dispatcher ->
        LatestValueSaver<String>(CoroutineScope(backgroundScope.coroutineContext + Job() + dispatcher), dispatcher, beforeFirstWrite, written::add)
    }

    @Test
    fun onlyTheLatestValueNotWrittenYetIsWritten() = runTest {
        val saver = saver()
        saver.save("first")
        saver.save("second")
        runCurrent()
        saver.save("third")
        runCurrent()
        assertEquals(listOf("second", "third"), written)
    }

    @Test
    fun closeAndFlushWritesTheLastValue() = runTest {
        val saver = saver()
        saver.save("first")
        saver.save("last")
        saver.closeAndFlush()
        assertEquals(listOf("last"), written)
    }

    @Test
    fun aSaveAfterClosingIsIgnored() = runTest {
        val saver = saver()
        saver.closeAndFlush()
        saver.save("late")
        runCurrent()
        assertEquals(emptyList(), written)
    }

    @Test
    fun nothingIsWrittenBeforeWhatRunsFirst() = runTest {
        val saver = saver(beforeFirstWrite = { written += "read" })
        saver.save("value")
        saver.closeAndFlush()
        assertEquals(listOf("read", "value"), written)
    }
}
