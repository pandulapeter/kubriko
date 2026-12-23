/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import com.agentclientprotocol.model.PermissionOption
import com.agentclientprotocol.model.RequestPermissionOutcome
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * What an agent asks to be allowed, one request at a time in the order they came (an agent may ask for several tool
 * calls at once), each waiting for the user's answer.
 */
internal class PermissionRequests {
    private val _current = MutableStateFlow<PermissionRequest?>(null)

    /**
     * The request the user is asked to answer, while there is one.
     */
    val current: StateFlow<PermissionRequest?> = _current.asStateFlow()
    private val queue = Mutex()
    private val cancellations = AtomicInteger()

    private val nextId = AtomicLong()

    @Volatile
    private var pending: Pending? = null

    private class Pending(val request: PermissionRequest, val answer: CompletableDeferred<RequestPermissionOutcome>)

    /**
     * Asks the user, once the requests before it were answered, unless they are all cancelled meanwhile.
     */
    val handler = PermissionHandler { toolCall, options ->
        val cancellationsAtRequest = cancellations.get()
        queue.withLock {
            if (cancellations.get() != cancellationsAtRequest) return@withLock RequestPermissionOutcome.Cancelled
            val answer = CompletableDeferred<RequestPermissionOutcome>()
            val request = PermissionRequest(toolCall, options, nextId.incrementAndGet())
            pending = Pending(request, answer)
            _current.value = request
            if (cancellations.get() != cancellationsAtRequest) answer.complete(RequestPermissionOutcome.Cancelled)
            try {
                answer.await()
            } finally {
                pending = null
                _current.value = null
            }
        }
    }

    /**
     * Answers [request] with [option], unless it is no longer the [current] one: a late second click must not answer the
     * request that took its place, which the user hasn't read.
     */
    fun answer(request: PermissionRequest, option: PermissionOption) {
        pending?.takeIf { it.request.id == request.id }?.answer?.complete(RequestPermissionOutcome.Selected(option.optionId))
    }

    /**
     * Cancels the [current] request and every one waiting for its turn.
     */
    fun cancelAll() {
        cancellations.incrementAndGet()
        pending?.answer?.complete(RequestPermissionOutcome.Cancelled)
    }
}
