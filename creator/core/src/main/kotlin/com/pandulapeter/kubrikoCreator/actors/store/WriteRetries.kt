/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * When [BlockTypesController] tries a failed batch again ([requestWrite]): after 2, 10, then every 30 seconds, unless a
 * change asks for a write sooner; and what it reports of the failures, each once until it changes.
 */
internal class WriteRetries(
    private val scope: CoroutineScope,
    private val listener: BlockTypesListener,
    private val requestWrite: () -> Unit,
) {
    private val _failure = MutableStateFlow<FailedWrite?>(null)

    /**
     * What the last batch couldn't write, or null if it succeeded.
     */
    val failure: StateFlow<FailedWrite?> = _failure.asStateFlow()
    private var retryJob: Job? = null
    private var consecutiveFailures = 0

    /**
     * Stops waiting for the next retry, since a write was asked for anyway.
     */
    fun cancel() {
        retryJob?.cancel()
    }

    fun onFailed(failure: FailedWrite) {
        val previous = _failure.value
        _failure.value = failure
        consecutiveFailures++
        val retryDelay = delayAfter(consecutiveFailures)
        retryJob?.cancel()
        retryJob = scope.launch {
            delay(retryDelay)
            requestWrite()
        }
        if (failure != previous) listener.onSaveFailed(failure)
    }

    fun onSucceeded() {
        consecutiveFailures = 0
        if (_failure.value != null) {
            _failure.value = null
            listener.onSavedAgain()
        }
    }

    companion object {
        private val RETRY_DELAYS = longArrayOf(2_000, 10_000, 30_000)

        /**
         * How many milliseconds to wait after as many failures in a row.
         */
        fun delayAfter(consecutiveFailures: Int): Long = RETRY_DELAYS[minOf(consecutiveFailures, RETRY_DELAYS.size) - 1]
    }
}
