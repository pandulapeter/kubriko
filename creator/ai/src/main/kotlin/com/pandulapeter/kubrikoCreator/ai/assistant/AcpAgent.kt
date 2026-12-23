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
import com.agentclientprotocol.client.ClientInfo
import com.agentclientprotocol.client.ClientSession
import com.agentclientprotocol.common.SessionCreationParameters
import com.agentclientprotocol.model.AgentCapabilities
import com.agentclientprotocol.model.AuthMethodId
import com.agentclientprotocol.model.ClientCapabilities
import com.agentclientprotocol.model.Implementation
import com.agentclientprotocol.model.McpServer
import com.agentclientprotocol.model.PROTOCOL_VERSION_V1
import com.agentclientprotocol.model.SessionId
import com.agentclientprotocol.model.SessionUpdate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.io.File
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * An ACP agent Kubriko Creator talks to: one process, started on first use, hosting many conversations. A process that
 * ends unasked is started again with its conversations loaded again (lost where the agent can't load them), unless it
 * keeps crashing right after starting; it is then [AgentState.Failed] until it is used again.
 *
 * Creator advertises neither file system nor terminal access: the agent works on the project's files with its own tools.
 *
 * @param scope Where the agent's connection runs; cancelling it ends the agent.
 * @param errorLog Where every process's standard error is kept for the user.
 * @param conversationCloseWait How long closing a conversation waits for the agent to answer `session/close`.
 * @param initializeTimeout How long a process that started has to answer `initialize` before it is stopped, which is long
 *   because `npx` and `uvx` download an agent before it can.
 */
public class AcpAgent(
    private val command: AgentCommand,
    private val launcher: AgentLauncher,
    private val clientInfo: ClientInfo,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val timeSource: TimeSource = TimeSource.Monotonic,
    private val errorLog: AgentErrorLog? = null,
    private val conversationCloseWait: Duration = CLOSE_WAIT,
    private val initializeTimeout: Duration = INITIALIZE_TIMEOUT,
) : AutoCloseable {
    private val _state = MutableStateFlow<AgentState>(AgentState.Stopped)
    internal val state = _state.asStateFlow()
    private val _errorOutput = MutableStateFlow(emptyList<String>())

    /**
     * The last lines the current (or last) process wrote to its standard error.
     */
    internal val errorOutput = _errorOutput.asStateFlow()
    private val _authStatus = MutableStateFlow<AuthStatus?>(null)

    /**
     * Who the agent works as, where it reports that (Claude Agent does), or null while it hasn't.
     */
    internal val authStatus = _authStatus.asStateFlow()
    private val _signInMethods = MutableStateFlow(emptyList<SignInMethod>())

    /**
     * The ways of signing in the agent offered when it last started.
     */
    internal val signInMethods = _signInMethods.asStateFlow()
    private val _capabilities = MutableStateFlow<AgentCapabilities?>(null)

    /**
     * What the agent said it can do when it last started.
     */
    internal val capabilities = _capabilities.asStateFlow()
    private val lifecycle = Mutex()

    @Volatile
    private var connection: AgentConnection? = null

    /**
     * The process that hasn't answered `initialize` yet, for [close] to stop.
     */
    @Volatile
    private var starting: AgentChannel? = null
    private val conversations = mutableListOf<AgentConversation>()
    private var crashesInARow = 0

    @Volatile
    private var isClosed = false
    private val connector = AgentConnector(
        command = command,
        clientInfo = clientInfo,
        scope = scope,
        ioDispatcher = ioDispatcher,
        timeSource = timeSource,
        initializeTimeout = initializeTimeout,
        onError = { line, lastLines ->
            errorLog?.append(line)
            _errorOutput.value = lastLines
        },
        onAuthStatus = { _authStatus.value = it },
    )

    /**
     * Starts the agent unless it runs already.
     *
     * @throws AgentStartException If it couldn't be started.
     */
    internal suspend fun start(): AgentInfo = lifecycle.withLock { connected().info }

    /**
     * Starts a conversation in [workingDirectory], with [mcpServers] as the agent's tools, chosen from what it advertises.
     *
     * @param opening What the conversation is started with, chosen from what the agent advertises.
     * @throws AgentStartException If the agent couldn't be started.
     */
    public suspend fun newConversation(
        workingDirectory: File,
        mcpServers: (AgentCapabilities) -> List<McpServer> = { emptyList() },
        opening: (AgentCapabilities) -> ConversationOpening = { ConversationOpening() },
        permissions: PermissionHandler = PermissionHandler.Reject,
    ): AgentConversation = lifecycle.withLock {
        val connection = connected()
        val capabilities = connection.info.capabilities
        val started = opening(capabilities)
        val parameters = SessionCreationParameters(workingDirectory.absolutePath, mcpServers(capabilities), _meta = started.meta)
        lateinit var conversation: AgentConversation
        val session = connection.client.newSession(parameters) { sessionId, _ ->
            conversation = AgentConversation(sessionId, parameters, this, permissions, started.firstPromptLead)
            conversation.operations
        }
        conversation.attach(session)
        conversations += conversation
        conversation
    }

    /**
     * Continues the conversation [id], which an earlier run of the agent started, with `session/load`, handing its
     * history to [onHistory] as the agent replays it.
     *
     * @param meta The `_meta` of `session/load`, chosen from what the agent advertises.
     * @throws ConversationLostException If the agent can't load conversations, or couldn't load this one.
     * @throws AgentStartException If the agent couldn't be started.
     */
    internal suspend fun resumeConversation(
        id: SessionId,
        workingDirectory: File,
        mcpServers: (AgentCapabilities) -> List<McpServer> = { emptyList() },
        meta: (AgentCapabilities) -> JsonElement? = { null },
        permissions: PermissionHandler = PermissionHandler.Reject,
        onHistory: suspend (SessionUpdate) -> Unit = {},
    ): AgentConversation = lifecycle.withLock {
        val connection = connected()
        val capabilities = connection.info.capabilities
        if (!capabilities.loadSession) throw ConversationLostException()
        val parameters = SessionCreationParameters(workingDirectory.absolutePath, mcpServers(capabilities), _meta = meta(capabilities))
        val conversation = AgentConversation(id, parameters, this, permissions)
        val session = try {
            conversation.collectingHistory(onHistory) { connection.client.loadSession(id, parameters, conversation.operations) }
        } catch (exception: Exception) {
            if (exception is CancellationException) throw exception
            throw ConversationLostException()
        }
        conversation.attach(session)
        conversations += conversation
        conversation
    }

    /**
     * Signs in with [method], one of [AgentInfo.authMethods] that the agent runs by itself.
     *
     * @throws AgentStartException If the agent couldn't be started.
     */
    internal suspend fun authenticate(method: AuthMethodId) {
        val client = lifecycle.withLock { connected().client }
        client.authenticate(method)
    }

    internal suspend fun sessionOf(conversation: AgentConversation): ClientSession = lifecycle.withLock {
        if (conversation !in conversations) throw ConversationLostException()
        endIfExiting()
        connected()
        conversation.currentSession() ?: throw ConversationLostException()
    }

    internal suspend fun close(conversation: AgentConversation) {
        val session = lifecycle.withLock {
            if (!conversations.remove(conversation)) return
            conversation.currentSession().takeIf { connection?.info?.capabilities?.sessionCapabilities?.close != null }
        }
        conversation.markLost()
        withTimeoutOrNull(conversationCloseWait) {
            try {
                session?.close()
            } catch (exception: CancellationException) {
                // The SDK fails the request with a cancellation of its own when the agent stops meanwhile.
                if (!currentCoroutineContext().isActive) throw exception
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun connected(): AgentConnection {
        if (isClosed) throw AgentClosedException()
        connection?.let { return it }
        if (_state.value is AgentState.Failed) crashesInARow = 0
        val connection = connect()
        // Stored before checking, so that a close() running meanwhile either sees it and stops it, or is seen here.
        this.connection = connection
        if (isClosed) {
            this.connection = null
            connection.shutDown(ioDispatcher)
            throw closedWhileStarting()
        }
        scope.launch {
            val exitCode = withContext(ioDispatcher) { connection.channel.awaitExit() }
            onExit(connection, exitCode)
        }
        reload(connection)
        _state.value = AgentState.Running(connection.info)
        return connection
    }

    private suspend fun connect(): AgentConnection {
        _state.value = AgentState.Starting
        _errorOutput.value = emptyList()
        errorLog?.started(command)
        try {
            // Stored as soon as it runs, before checking, as the connection is, for a close() running meanwhile.
            val channel = withContext(ioDispatcher) { launcher.launch(command).also { starting = it } }
            if (isClosed) {
                withContext(ioDispatcher + NonCancellable) { channel.stop() }
                throw closedWhileStarting()
            }
            return connector.connect(channel).also {
                _signInMethods.value = SignInMethod.of(it.info.authMethods, command)
                _capabilities.value = it.info.capabilities
            }
        } catch (exception: AgentStartException) {
            if (isClosed) throw closedWhileStarting()
            _state.value = AgentState.Failed(exception.exitCode, exception.errorOutput)
            throw exception
        } catch (exception: IOException) {
            if (isClosed) throw closedWhileStarting()
            _state.value = AgentState.Failed(null, emptyList())
            throw AgentStartException(null, emptyList(), exception)
        } catch (exception: CancellationException) {
            // A caller cancelled during the launch never gets the process it started.
            starting?.let { withContext(ioDispatcher + NonCancellable) { it.stop() } }
            throw exception
        } finally {
            starting = null
        }
    }

    /**
     * What a start that [close] ended throws, leaving the state as [close] set it however the two interleaved.
     */
    private fun closedWhileStarting(): AgentClosedException {
        _state.value = AgentState.Stopped
        return AgentClosedException()
    }

    /**
     * Loads every conversation of an earlier process into [connection], and gives up on those it can't load.
     */
    private suspend fun reload(connection: AgentConnection) {
        for (conversation in conversations) {
            if (conversation.currentSession()?.client === connection.client) continue
            if (!connection.info.capabilities.loadSession) {
                conversation.markLost()
                continue
            }
            try {
                conversation.attach(conversation.replaying { connection.client.loadSession(conversation.id, conversation.parameters, conversation.operations) })
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                conversation.markLost()
            }
        }
        conversations.removeAll { it.isLost.value }
    }

    private suspend fun onExit(connection: AgentConnection, exitCode: Int) = lifecycle.withLock { handleExit(connection, exitCode) }

    /**
     * Handles the exit of the process whose output has ended already rather than handing out its conversations'
     * sessions, which a prompt sent right after a crash would otherwise reach before [onExit] runs. A process that keeps
     * running without its output can't answer anything, so it is stopped.
     */
    private suspend fun endIfExiting() {
        val ending = connection?.takeIf { it.outputEnded.isCompleted } ?: return
        val exitCode = withTimeoutOrNull(EXIT_WAIT) { withContext(ioDispatcher) { ending.channel.awaitExit() } }
            ?: withContext(ioDispatcher + NonCancellable) {
                ending.channel.stop()
                ending.channel.awaitExit()
            }
        handleExit(ending, exitCode)
    }

    /**
     * What [onExit] does, for a caller that holds the lifecycle lock.
     */
    private suspend fun handleExit(connection: AgentConnection, exitCode: Int) {
        if (this.connection !== connection) return
        this.connection = null
        withTimeoutOrNull(EXIT_WAIT) { connection.errorReader.join() }
        connection.shutDown(ioDispatcher)
        if (isClosed) return
        crashesInARow = if (connection.startedAt.elapsedNow() < STABLE_UPTIME) crashesInARow + 1 else 1
        when {
            crashesInARow > MAXIMUM_RESTARTS -> _state.value = AgentState.Failed(exitCode, _errorOutput.value)
            conversations.isEmpty() -> _state.value = AgentState.Stopped
            else -> try {
                connected()
            } catch (_: AgentStartException) {
            } catch (_: AgentClosedException) {
                // Closed while the process ended, which close() doesn't wait for.
            }
        }
    }

    /**
     * Ends the agent's process, one still starting too. Its conversations can't be continued.
     */
    override fun close() {
        isClosed = true
        starting?.stop()
        connection?.let {
            it.scope.cancel()
            it.channel.stop()
        }
        connection = null
        _state.value = AgentState.Stopped
    }

    public companion object {
        private const val MAXIMUM_RESTARTS = 3
        private val STABLE_UPTIME = 30.seconds
        private val EXIT_WAIT = 2.seconds
        private val CLOSE_WAIT = 2.seconds
        private val INITIALIZE_TIMEOUT = 3.minutes

        /**
         * What Kubriko Creator, at [version], tells agents about itself: protocol version 1, and terminal sign-in.
         */
        public fun clientInfo(version: String): ClientInfo = ClientInfo(
            protocolVersion = PROTOCOL_VERSION_V1,
            capabilities = ClientCapabilities(_meta = buildJsonObject { put(TERMINAL_AUTH, JsonPrimitive(true)) }),
            implementation = Implementation(name = "kubriko-creator", version = version, title = "Kubriko Creator"),
            supportedProtocolVersions = setOf(PROTOCOL_VERSION_V1),
        )

        private const val TERMINAL_AUTH = "terminal-auth"
    }
}
