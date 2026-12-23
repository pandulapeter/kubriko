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

import com.agentclientprotocol.agent.AgentInfo
import com.agentclientprotocol.client.Client
import com.agentclientprotocol.client.ClientSession
import com.agentclientprotocol.model.SessionId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark

/**
 * An agent's process that answered `initialize` ([AgentConnector]).
 *
 * @param scope Where everything that talks to the process runs.
 * @param errorOutput The last lines the process wrote to its standard error.
 * @param outputEnded Completed once the agent's output ends, which a crashing process's does a moment before it exits.
 */
internal class AgentConnection(
    val channel: AgentChannel,
    val scope: CoroutineScope,
    val client: Client,
    val info: AgentInfo,
    val errorOutput: StateFlow<List<String>>,
    private val errorReader: Job,
    val startedAt: TimeMark,
    val outputEnded: Deferred<Unit>,
    private val ioDispatcher: CoroutineDispatcher,
) {
    /**
     * Whether the agent takes `session/close`.
     */
    val canCloseSessions get() = info.capabilities.sessionCapabilities.close != null

    /**
     * Runs [request], which asks the process to open a session, waiting at most [timeout] for its answer.
     *
     * @throws AgentStartException If the process ended meanwhile, or didn't answer in time.
     */
    suspend fun <T : Any> opening(timeout: Duration, request: suspend () -> T): T {
        val opened = try {
            withTimeoutOrNull(timeout) { request() }
        } catch (exception: CancellationException) {
            // The SDK fails a request with a CancellationException of its own when the process closes its streams.
            currentCoroutineContext().ensureActive()
            val exitCode = awaitExit()
            throw AgentStartException(exitCode, errorOutput.value, exception)
        }
        return opened ?: throw AgentStartException(exitCode = null, errorOutput = errorOutput.value, isTimedOut = true)
    }

    /**
     * A load nobody waits for any more, which the agent may still be answering.
     *
     * @param over Completes once the agent answered and the session it opened was let go of.
     */
    private class AbandonedLoad(
        val loading: Deferred<ClientSession>,
        val over: Job,
    )

    private val abandonedLoads = ConcurrentHashMap<SessionId, AbandonedLoad>()

    /**
     * Runs [request], which loads the conversation [id], as [opening] does. One given up on goes on until the agent answers
     * it, and the next one for [id] waits for that, for [timeout] at most: the agent replays the history under the same ID
     * for both, so that the rest of the first replay would be taken for the second's.
     *
     * @throws AgentStartException If the process ended meanwhile, or didn't answer in time.
     */
    suspend fun load(id: SessionId, timeout: Duration, request: suspend () -> ClientSession): ClientSession {
        abandonedLoads[id]?.let { abandoned ->
            withTimeoutOrNull(timeout) { abandoned.over.join() } ?: abandoned.loading.cancel()
            abandoned.over.join()
        }
        val loading = scope.async { request() }
        try {
            return opening(timeout) { loading.await() }
        } catch (exception: Exception) {
            abandonedLoads[id] = AbandonedLoad(loading, over = scope.launch { runIgnoringFailure { loading.await().forget() } })
            throw exception
        }
    }

    /**
     * The exit code of the process, whose output ended, and everything it wrote to its standard error in [errorOutput], or
     * null if it keeps running.
     */
    suspend fun awaitExit(): Int? {
        val exitCode = withTimeoutOrNull(EXIT_WAIT) { withContext(ioDispatcher) { channel.awaitExit() } }
        withTimeoutOrNull(EXIT_WAIT) { errorReader.join() }
        return exitCode
    }

    suspend fun shutDown() {
        scope.cancel()
        withContext(ioDispatcher + NonCancellable) { channel.stop() }
    }

    private companion object {
        val EXIT_WAIT = 2.seconds
    }
}
