/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

/**
 * The changes requested of a [CommandExecutor] that haven't finished yet, from the moment they were requested, so that a
 * closing workspace waits for those it already accepted, including the ones still waiting for the change lock, and
 * accepts no more.
 */
internal class ChangesInFlight {
    private val count = MutableStateFlow(0)

    /**
     * Whether the workspace is closing, after which no new change is accepted. Read and set on the main thread only.
     */
    var isClosed = false
        private set

    /**
     * Counts [job] as in flight until it completes, however it completes, even if it never ran.
     */
    fun track(job: () -> Job) {
        count.update { it + 1 }
        val started = try {
            job()
        } catch (throwable: Throwable) {
            count.update { it - 1 }
            throw throwable
        }
        started.invokeOnCompletion { count.update { it - 1 } }
    }

    /**
     * Runs [change], counting it as in flight while it runs.
     */
    suspend fun <T> counting(change: suspend () -> T): T {
        count.update { it + 1 }
        try {
            return change()
        } finally {
            count.update { it - 1 }
        }
    }

    /**
     * Accepts no new change from now on, and returns once every change accepted before has finished.
     */
    suspend fun closeAndAwaitIdle() {
        isClosed = true
        count.first { it == 0 }
    }
}
