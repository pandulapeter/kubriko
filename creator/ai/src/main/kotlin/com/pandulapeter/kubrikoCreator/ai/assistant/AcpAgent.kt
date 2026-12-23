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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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
import java.util.concurrent.CopyOnWriteArrayList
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
 * @param sessionTimeout How long the agent has to start or load a conversation, which is long since it may connect to
 *   MCP servers of the user's and replays the whole history of one it loads.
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
    initializeTimeout: Duration = INITIALIZE_TIMEOUT,
    private val sessionTimeout: Duration = SESSION_TIMEOUT,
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

    /**
     * Held while the agent's process starts or its exit is handled, never while a conversation is opened, so that one the
     * agent doesn't answer about holds up no other.
     */
    private val lifecycle = Mutex()

    @Volatile
    private var connection: AgentConnection? = null

    /**
     * The process that hasn't answered `initialize` yet, for [close] to stop.
     */
    @Volatile
    private var starting: AgentChannel? = null
    private val conversations = CopyOnWriteArrayList<AgentConversation>()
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
    internal suspend fun start(): AgentInfo = running().info

    /**
     * Starts a conversation in [workingDirectory], with [mcpServers] as the agent's tools, chosen from what it advertises.
     *
     * @param opening What the conversation is started with, chosen from what the agent advertises.
     * @throws AgentStartException If the agent couldn't be started, or didn't answer.
     */
    public suspend fun newConversation(
        workingDirectory: File,
        mcpServers: (AgentCapabilities) -> List<McpServer> = { emptyList() },
        opening: (AgentCapabilities) -> ConversationOpening = { ConversationOpening() },
        permissions: PermissionHandler = PermissionHandler.Reject,
    ): AgentConversation {
        val connection = running()
        val capabilities = connection.info.capabilities
        val started = opening(capabilities)
        val parameters = SessionCreationParameters(workingDirectory.absolutePath, mcpServers(capabilities), _meta = started.meta)
        val conversation = AgentConversation(earlierId = null, parameters, this, permissions, sessionTimeout, started.firstPromptLead)
        conversation.sessionOn(connection)
        conversations += conversation
        return conversation
    }

    /**
     * Continues the conversation [id], which an earlier run of the agent started, with `session/load`, handing its
     * history to [onHistory] as the agent replays it.
     *
     * @param meta The `_meta` of `session/load`, chosen from what the agent advertises.
     * @throws ConversationLostException If the agent can't load conversations, or no longer has this one.
     * @throws AgentStartException If the agent couldn't be started, or didn't answer.
     */
    internal suspend fun resumeConversation(
        id: SessionId,
        workingDirectory: File,
        mcpServers: (AgentCapabilities) -> List<McpServer> = { emptyList() },
        meta: (AgentCapabilities) -> JsonElement? = { null },
        permissions: PermissionHandler = PermissionHandler.Reject,
        onHistory: suspend (SessionUpdate) -> Unit = {},
    ): AgentConversation {
        val connection = running()
        val capabilities = connection.info.capabilities
        val parameters = SessionCreationParameters(workingDirectory.absolutePath, mcpServers(capabilities), _meta = meta(capabilities))
        val conversation = AgentConversation(id, parameters, this, permissions, sessionTimeout)
        conversation.sessionOn(connection, onHistory)
        conversations += conversation
        return conversation
    }

    /**
     * Signs in with [method], one of [AgentInfo.authMethods] that the agent runs by itself.
     *
     * @throws AgentStartException If the agent couldn't be started.
     */
    internal suspend fun authenticate(method: AuthMethodId) {
        running().client.authenticate(method)
    }

    /**
     * The session of [conversation], once the agent runs and has opened it again if it was restarted since.
     *
     * @throws ConversationLostException If the conversation was lost or closed.
     * @throws AgentStartException If the agent couldn't be started, or didn't answer.
     */
    internal suspend fun sessionOf(conversation: AgentConversation): ClientSession {
        if (conversation !in conversations) throw ConversationLostException()
        return open(conversation, running())
    }

    private suspend fun open(conversation: AgentConversation, connection: AgentConnection) = try {
        conversation.sessionOn(connection)
    } catch (exception: ConversationLostException) {
        conversations -= conversation
        throw exception
    }

    internal suspend fun close(conversation: AgentConversation) {
        if (!conversations.remove(conversation)) return
        val connection = connection
        val session = conversation.currentSession()?.takeIf { connection?.canCloseSessions == true && it.client === connection.client }
        conversation.markLost()
        withTimeoutOrNull(conversationCloseWait) { runIgnoringFailure { session?.close() } }
    }

    private suspend fun running(): AgentConnection = lifecycle.withLock {
        endIfExiting()
        connected()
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
            connection.shutDown()
            throw closedWhileStarting()
        }
        scope.launch {
            val exitCode = withContext(ioDispatcher) { connection.channel.awaitExit() }
            onExit(connection, exitCode)
        }
        _state.value = AgentState.Running(connection.info)
        // Each by itself, so that one the agent doesn't answer about holds up no other; one that fails is tried again when used.
        conversations.forEach { conversation -> connection.scope.launch { runIgnoringFailure { open(conversation, connection) } } }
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
            _state.value = AgentState.Stopped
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

    private suspend fun onExit(connection: AgentConnection, exitCode: Int) = lifecycle.withLock { handleExit(connection, exitCode) }

    /**
     * Handles the exit of the process whose output has ended already rather than handing out its conversations'
     * sessions, which a prompt sent right after a crash would otherwise reach before [onExit] runs. A process that keeps
     * running without its output can't answer anything, so it is stopped.
     */
    private suspend fun endIfExiting() {
        val ending = connection?.takeIf { it.outputEnded.isCompleted } ?: return
        val exitCode = ending.awaitExit()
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
        withContext(NonCancellable) {
            connection.awaitExit()
            connection.shutDown()
            conversations.forEach { it.onProcessEnded() }
        }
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
        private val CLOSE_WAIT = 2.seconds
        private val INITIALIZE_TIMEOUT = 3.minutes
        private val SESSION_TIMEOUT = 2.minutes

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
