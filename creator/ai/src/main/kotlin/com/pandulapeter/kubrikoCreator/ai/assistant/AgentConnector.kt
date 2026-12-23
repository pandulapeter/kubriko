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
import com.agentclientprotocol.client.ClientInfo
import com.agentclientprotocol.model.AcpMethod
import com.agentclientprotocol.model.AcpNotification
import com.agentclientprotocol.protocol.Protocol
import com.agentclientprotocol.transport.StdioTransport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Connects to an agent's process that was launched: speaks ACP over its streams until it has answered `initialize`.
 *
 * @param initializeTimeout How long the process has to answer.
 * @param onError Called with each line the process writes to its standard error, and with its last lines.
 * @param onAuthStatus Called whenever the agent says who it works as.
 */
internal class AgentConnector(
    private val command: AgentCommand,
    private val clientInfo: ClientInfo,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val timeSource: TimeSource,
    private val initializeTimeout: Duration,
    private val onError: (line: String, lastLines: List<String>) -> Unit,
    private val onAuthStatus: (AuthStatus) -> Unit,
) {
    private sealed interface InitializeOutcome {

        class Answered(val info: AgentInfo) : InitializeOutcome

        data object Failed : InitializeOutcome

        data object TimedOut : InitializeOutcome
    }

    /**
     * Connects to the process behind [channel], which is stopped if it doesn't answer.
     *
     * @throws AgentStartException If it ended, or didn't answer in time.
     */
    suspend fun connect(channel: AgentChannel): AgentConnection {
        val connectionScope = CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job]))
        val errorOutput = MutableStateFlow(emptyList<String>())
        val errorReader = connectionScope.launch(ioDispatcher) {
            channel.errors.bufferedReader().forEachLine { line ->
                onError(line, errorOutput.updateAndGet { (it + line).takeLast(ERROR_OUTPUT_SIZE) })
            }
        }
        val outputEnded = CompletableDeferred<Unit>()
        val client = connectionScope.clientOf(channel, outputEnded)
        val exit = connectionScope.async(ioDispatcher) { channel.awaitExit() }
        val initializing = connectionScope.async { client.initialize(clientInfo) }
        val outcome = try {
            withTimeoutOrNull(initializeTimeout) {
                select<InitializeOutcome> {
                    initializing.onAwait { InitializeOutcome.Answered(it) }
                    exit.onAwait { InitializeOutcome.Failed }
                }
            } ?: InitializeOutcome.TimedOut
        } catch (exception: CancellationException) {
            // The SDK fails a request with a CancellationException of its own when the process closes its streams.
            if (currentCoroutineContext().isActive) {
                InitializeOutcome.Failed
            } else {
                shutDown(connectionScope, channel)
                throw exception
            }
        } catch (exception: Exception) {
            InitializeOutcome.Failed
        }
        if (outcome !is InitializeOutcome.Answered) {
            val isTimedOut = outcome == InitializeOutcome.TimedOut
            val cause = initializing.failure()
            val exitCode = if (isTimedOut) null else withTimeoutOrNull(EXIT_WAIT) { exit.await() }
            if (exitCode != null) withTimeoutOrNull(EXIT_WAIT) { errorReader.join() }
            shutDown(connectionScope, channel)
            throw AgentStartException(exitCode, errorOutput.value, cause, isTimedOut)
        }
        exit.cancel()
        return AgentConnection(channel, connectionScope, client, outcome.info, errorOutput, errorReader, timeSource.markNow(), outputEnded, ioDispatcher)
    }

    private fun CoroutineScope.clientOf(channel: AgentChannel, outputEnded: CompletableDeferred<Unit>): Client {
        val reader = channel.fromAgent.bufferedReader()
        val writer = channel.toAgent.bufferedWriter()
        val transport = StdioTransport(
            parentScope = this,
            ioDispatcher = ioDispatcher,
            input = flow {
                try {
                    while (true) emit(reader.readLine() ?: break)
                } finally {
                    outputEnded.complete(Unit)
                }
            },
            output = { line ->
                writer.write(line)
                writer.newLine()
                writer.flush()
            },
            name = command.program,
        )
        val protocol = Protocol(this, transport)
        protocol.setNotificationHandlerRaw(authStatusUpdate, coroutineContext) { notification ->
            AuthStatus.parse(notification.params)?.let(onAuthStatus)
        }
        return Client(protocol).also { protocol.start() }
    }

    private suspend fun shutDown(connectionScope: CoroutineScope, channel: AgentChannel) = withContext(NonCancellable) {
        connectionScope.cancel()
        withContext(ioDispatcher) { channel.stop() }
    }

    private companion object {
        const val ERROR_OUTPUT_SIZE = 50
        val EXIT_WAIT = 2.seconds
        val authStatusUpdate = AcpMethod.AcpNotificationMethod(AuthStatus.METHOD, AuthStatusNotification.serializer())
    }
}

/**
 * The shape the SDK needs for an extension notification; [AuthStatus.parse] reads its parameters.
 */
@Serializable
private class AuthStatusNotification(
    @Suppress("PropertyName") override val _meta: JsonElement? = null,
) : AcpNotification

@OptIn(ExperimentalCoroutinesApi::class)
private fun Deferred<*>.failure() = if (isCompleted) getCompletionExceptionOrNull() else null
