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
import com.agentclientprotocol.agent.AgentSession
import com.agentclientprotocol.agent.AgentSupport
import com.agentclientprotocol.agent.client
import com.agentclientprotocol.client.ClientInfo
import com.agentclientprotocol.common.Event
import com.agentclientprotocol.common.SessionCreationParameters
import com.agentclientprotocol.common.notify
import com.agentclientprotocol.model.AgentCapabilities
import com.agentclientprotocol.model.AuthEnvVar
import com.agentclientprotocol.model.AuthMethod
import com.agentclientprotocol.model.AuthMethodId
import com.agentclientprotocol.model.AuthenticateResponse
import com.agentclientprotocol.model.AvailableCommand
import com.agentclientprotocol.model.CloseSessionResponse
import com.agentclientprotocol.model.ContentBlock
import com.agentclientprotocol.model.McpCapabilities
import com.agentclientprotocol.model.PermissionOption
import com.agentclientprotocol.model.PermissionOptionId
import com.agentclientprotocol.model.PermissionOptionKind
import com.agentclientprotocol.model.PlanEntry
import com.agentclientprotocol.model.PlanEntryPriority
import com.agentclientprotocol.model.PlanEntryStatus
import com.agentclientprotocol.model.PromptResponse
import com.agentclientprotocol.model.RequestPermissionOutcome
import com.agentclientprotocol.model.SessionCapabilities
import com.agentclientprotocol.model.SessionCloseCapabilities
import com.agentclientprotocol.model.SessionConfigId
import com.agentclientprotocol.model.SessionConfigOption
import com.agentclientprotocol.model.SessionConfigOptionCategory
import com.agentclientprotocol.model.SessionConfigOptionValue
import com.agentclientprotocol.model.SessionConfigSelectOption
import com.agentclientprotocol.model.SessionConfigSelectOptions
import com.agentclientprotocol.model.SessionConfigValueId
import com.agentclientprotocol.model.SessionId
import com.agentclientprotocol.model.SessionUpdate
import com.agentclientprotocol.model.SetSessionConfigOptionResponse
import com.agentclientprotocol.model.StopReason
import com.agentclientprotocol.model.ToolCallId
import com.agentclientprotocol.model.ToolCallLocation
import com.agentclientprotocol.model.ToolCallStatus
import com.agentclientprotocol.model.ToolKind
import com.agentclientprotocol.protocol.JsonRpcException
import com.agentclientprotocol.rpc.JsonRpcErrorCode
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration

/**
 * An ACP agent built on the Kotlin SDK's agent side, answering prompts by their text:
 * - `hello`: two message chunks, then the end of the turn;
 * - `edit`: asks for permission to edit, then says which option was chosen (or `cancelled`);
 * - `wait`: works until cancelled;
 * - `fail`: a message, then an error;
 * - `expire`: a message, then the `authRequired` error, since the sign-in ran out ([isSignedIn] turns false);
 * - `crash`: the process ends with exit code 1;
 * - `later`: ends the turn, then sends a message outside any prompt;
 * - `write later`: ends the turn, then reports editing [WRITTEN_FILE], as a task left in the background would;
 * - `read later`: the same for reading it;
 * - `start writing`: ends the turn, then reports beginning to edit [WRITTEN_FILE], and never that it ended;
 * - `finish writing`: reports that the edit `start writing` began ended;
 * - `tool`: a plan, a tool call of Kubriko Creator's that completes, and a message;
 * - `propose`: a plan of two steps it hasn't started, and a message asking for its approval;
 * - `model`: says which model the conversation uses (`sonnet` or `opus`);
 * - `write`: reports editing [WRITTEN_FILE] with its own tool without asking;
 * - `fail to write`: the same, but the tool fails.
 *
 * While [isSignedIn] is false, every prompt is refused with the `authRequired` error, after announcing its commands
 * again, as an agent may at any time. The agent offers an agent sign-in method and a terminal one, whose `_meta["terminal-auth"]` runs [TERMINAL_LOGIN].
 *
 * Every conversation offers a `model` option, `sonnet` or `opus`, and announces a `compact` slash command as soon as it starts.
 * A change of model is refused while [isSignedIn] is false too, and for the value [REFUSED_MODEL]; one to [SLOW_MODEL]
 * takes [SLOW_MODEL_DELAY] milliseconds.
 *
 * @param supportsHttpMcp Whether the agent advertises taking HTTP MCP servers.
 * @param capabilitiesMeta The `_meta` of the capabilities the agent advertises, through which it offers extensions.
 * @param exitsAtStart The exit code the process ends with right after starting, or null if it doesn't.
 * @param sessionClose Run when a conversation is closed (`session/close`), which the agent then advertises; without
 *   it, the agent can't close conversations.
 * @param missedStops How many requests to stop a turn the agent never hears of, as one that overtook its prompt.
 * @param ignoresStop Whether the agent goes on with its turn when it is asked to stop.
 * @param onNewSession Run before the agent answers `session/new`, on its process's channel, which it may end or never return.
 * @param onLoadSession The same for `session/load`, given the conversation asked for.
 * @param crashExitDelay How long after its streams close a `crash` ends the process, as a real process exits a moment
 *   after its output ends.
 */
public class FakeAgent(
    private val supportsLoading: Boolean = true,
    private val supportsHttpMcp: Boolean = false,
    private val capabilitiesMeta: JsonElement? = null,
    val exitsAtStart: Int? = null,
    private val answersInitialize: Boolean = true,
    private val isSignedIn: AtomicBoolean = AtomicBoolean(true),
    private val sessionClose: (suspend () -> Unit)? = null,
    private val crashExitDelay: Duration = Duration.ZERO,
    missedStops: Int = 0,
    private val ignoresStop: Boolean = false,
    private val onNewSession: suspend FakeAgentChannel.() -> Unit = {},
    private val onLoadSession: suspend FakeAgentChannel.(SessionId) -> Unit = {},
) {
    val clientInfos = CopyOnWriteArrayList<ClientInfo>()
    val newSessions = CopyOnWriteArrayList<SessionCreationParameters>()
    val loadedSessions = CopyOnWriteArrayList<SessionId>()
    val loadedSessionParameters = CopyOnWriteArrayList<SessionCreationParameters>()
    val prompts = CopyOnWriteArrayList<String>()

    /**
     * How many times a turn was asked to stop (`session/cancel`), as a real agent hears it.
     */
    val turnStops = AtomicInteger()

    private val stopsLeftToMiss = AtomicInteger(missedStops)

    /**
     * Whether the agent hears of [line], which Kubriko Creator sent it.
     */
    fun hears(line: String) = STOP_METHOD !in line || stopsLeftToMiss.getAndDecrement() <= 0

    /**
     * How many changes of model have begun, finished or not.
     */
    val modelChangesBegun = AtomicInteger()

    /**
     * What came before the user's text in the prompts: what Kubriko Creator told the agent on top.
     */
    val leadingTexts = CopyOnWriteArrayList<String>()

    /**
     * What else came before the user's text: links to what the user was looking at.
     */
    val leadingBlocks = CopyOnWriteArrayList<ContentBlock>()
    val authenticated = CopyOnWriteArrayList<AuthMethodId>()

    fun support(channel: FakeAgentChannel) = object : AgentSupport {
        override suspend fun initialize(clientInfo: ClientInfo): AgentInfo {
            clientInfos += clientInfo
            if (!answersInitialize) awaitCancellation()
            channel.writeError("Fake agent started.")
            return AgentInfo(
                capabilities = AgentCapabilities(
                    loadSession = supportsLoading,
                    mcpCapabilities = McpCapabilities(http = supportsHttpMcp),
                    sessionCapabilities = SessionCapabilities(close = sessionClose?.let { SessionCloseCapabilities() }),
                    _meta = capabilitiesMeta,
                ),
                authMethods = listOf(
                    AuthMethod.AgentAuth(AuthMethodId(AGENT_LOGIN), "Fake login"),
                    AuthMethod.TerminalAuth(
                        id = AuthMethodId("terminal-login"),
                        name = "Terminal login",
                        args = listOf("--cli", "login"),
                        _meta = buildJsonObject {
                            putJsonObject("terminal-auth") {
                                put("command", TERMINAL_LOGIN)
                                putJsonArray("args") { add("login") }
                            }
                        },
                    ),
                    AuthMethod.EnvVarAuth(AuthMethodId("variables"), "Variables", vars = listOf(AuthEnvVar("FAKE_API_KEY"))),
                ),
            )
        }

        override suspend fun authenticate(methodId: AuthMethodId, _meta: JsonElement?): AuthenticateResponse {
            authenticated += methodId
            isSignedIn.set(true)
            return AuthenticateResponse()
        }

        override suspend fun createSession(sessionParameters: SessionCreationParameters): AgentSession {
            newSessions += sessionParameters
            channel.onNewSession()
            return Session(SessionId("session-${sessionCount.incrementAndGet()}"), channel, isLoaded = false)
        }

        override suspend fun loadSession(sessionId: SessionId, sessionParameters: SessionCreationParameters): AgentSession {
            loadedSessions += sessionId
            loadedSessionParameters += sessionParameters
            channel.onLoadSession(sessionId)
            return Session(sessionId, channel, isLoaded = true)
        }
    }

    private inner class Session(
        override val sessionId: SessionId,
        private val channel: FakeAgentChannel,
        private val isLoaded: Boolean,
    ) : AgentSession {
        private var model = "sonnet"

        override val configOptions
            get() = listOf(
                SessionConfigOption.select(
                    id = MODEL,
                    name = "Model",
                    currentValue = model,
                    options = SessionConfigSelectOptions.Flat(
                        listOf(
                            SessionConfigSelectOption(SessionConfigValueId("sonnet"), "Sonnet"),
                            SessionConfigSelectOption(SessionConfigValueId("opus"), "Opus"),
                        ),
                    ),
                    category = SessionConfigOptionCategory.MODEL,
                ),
            )

        override suspend fun setConfigOption(configId: SessionConfigId, value: SessionConfigOptionValue, _meta: JsonElement?): SetSessionConfigOptionResponse {
            val text = (value as SessionConfigOptionValue.StringValue).value
            if (configId.value == MODEL) {
                modelChangesBegun.incrementAndGet()
                if (!isSignedIn.get()) throw JsonRpcException(JsonRpcErrorCode.AUTH_REQUIRED.code, "Authentication required")
                if (text == REFUSED_MODEL) throw JsonRpcException(JsonRpcErrorCode.INVALID_PARAMS.code, "No such model")
                if (text == SLOW_MODEL) delay(SLOW_MODEL_DELAY)
            }
            model = text
            return SetSessionConfigOptionResponse(configOptions)
        }

        override suspend fun cancel() {
            turnStops.incrementAndGet()
            if (!ignoresStop) super.cancel()
        }

        override suspend fun close(_meta: JsonElement?): CloseSessionResponse {
            sessionClose?.invoke()
            return CloseSessionResponse()
        }

        private val commands = SessionUpdate.AvailableCommandsUpdate(listOf(AvailableCommand(COMPACT, "Compact the conversation")))

        override suspend fun postInitialize() {
            currentCoroutineContext().client.notify(commands)
        }

        override suspend fun replayHistory() {
            if (isLoaded) currentCoroutineContext().client.notify(message(HISTORY))
        }

        override suspend fun prompt(content: List<ContentBlock>, _meta: JsonElement?) = flow {
            val text = (content.last() as ContentBlock.Text).text
            prompts += text
            content.dropLast(1).forEach { block ->
                when (block) {
                    is ContentBlock.Text -> leadingTexts += block.text
                    else -> leadingBlocks += block
                }
            }
            if (!isSignedIn.get()) {
                emit(Event.SessionUpdateEvent(commands))
                throw JsonRpcException(JsonRpcErrorCode.AUTH_REQUIRED.code, "Authentication required")
            }
            when (text) {
                "hello" -> {
                    emit(Event.SessionUpdateEvent(message("Hi")))
                    emit(Event.SessionUpdateEvent(message(" there")))
                }
                "edit" -> {
                    val outcome = currentCoroutineContext().client.requestPermissions(
                        SessionUpdate.ToolCallUpdate(ToolCallId("edit-1"), title = "Run a command", kind = ToolKind.EXECUTE),
                        listOf(
                            PermissionOption(PermissionOptionId("allow"), "Allow", PermissionOptionKind.ALLOW_ONCE),
                            PermissionOption(PermissionOptionId("reject"), "Reject", PermissionOptionKind.REJECT_ONCE),
                        ),
                    ).outcome
                    emit(Event.SessionUpdateEvent(message((outcome as? RequestPermissionOutcome.Selected)?.optionId?.value ?: "cancelled")))
                }
                "tool" -> {
                    emit(Event.SessionUpdateEvent(SessionUpdate.PlanUpdate(listOf(PlanEntry("List the Scenes", PlanEntryPriority.HIGH, PlanEntryStatus.IN_PROGRESS)))))
                    emit(Event.SessionUpdateEvent(SessionUpdate.ToolCall(ToolCallId("tool-1"), "mcp__kubriko-creator__read_console", status = ToolCallStatus.PENDING)))
                    emit(Event.SessionUpdateEvent(SessionUpdate.ToolCallUpdate(ToolCallId("tool-1"), status = ToolCallStatus.COMPLETED)))
                    emit(Event.SessionUpdateEvent(message("Done")))
                }
                "propose" -> {
                    val steps = listOf("Add a Lives Property", "Lose a life when the ball falls")
                    emit(Event.SessionUpdateEvent(SessionUpdate.PlanUpdate(steps.map { PlanEntry(it, PlanEntryPriority.MEDIUM, PlanEntryStatus.PENDING) })))
                    emit(Event.SessionUpdateEvent(message("Shall I go ahead?")))
                }
                "write", "fail to write" -> {
                    emit(Event.SessionUpdateEvent(SessionUpdate.ToolCall(ToolCallId("write-1"), "Edit a file", kind = ToolKind.EDIT, status = ToolCallStatus.PENDING, locations = listOf(ToolCallLocation(WRITTEN_FILE)))))
                    emit(Event.SessionUpdateEvent(SessionUpdate.ToolCallUpdate(ToolCallId("write-1"), status = if (text == "write") ToolCallStatus.COMPLETED else ToolCallStatus.FAILED)))
                }
                "model" -> emit(Event.SessionUpdateEvent(message(model)))
                "wait" -> awaitCancellation()
                "fail" -> {
                    emit(Event.SessionUpdateEvent(message("Working")))
                    delay(ERROR_DELAY)
                    throw JsonRpcException(JsonRpcErrorCode.INTERNAL_ERROR.code, "Usage limit reached")
                }
                "expire" -> {
                    emit(Event.SessionUpdateEvent(message("Working")))
                    delay(ERROR_DELAY)
                    isSignedIn.set(false)
                    throw JsonRpcException(JsonRpcErrorCode.AUTH_REQUIRED.code, "Authentication required")
                }
                "crash" -> {
                    channel.writeError("Fake agent crashed.")
                    channel.crash(1, exitDelay = crashExitDelay)
                    awaitCancellation()
                }
                "later" -> {
                    val client = currentCoroutineContext().client
                    channel.agentScope.launch {
                        delay(50)
                        client.notify(message(LATER))
                    }
                }
                "start writing" -> {
                    val client = currentCoroutineContext().client
                    channel.agentScope.launch {
                        delay(50)
                        client.notify(SessionUpdate.ToolCall(ToolCallId(LATE_CALL), "Edit a file", kind = ToolKind.EDIT, status = ToolCallStatus.IN_PROGRESS, locations = listOf(ToolCallLocation(WRITTEN_FILE))))
                    }
                }
                "finish writing" -> emit(Event.SessionUpdateEvent(SessionUpdate.ToolCallUpdate(ToolCallId(LATE_CALL), status = ToolCallStatus.COMPLETED)))
                "write later", "read later" -> {
                    val kind = if (text == "write later") ToolKind.EDIT else ToolKind.READ
                    val client = currentCoroutineContext().client
                    channel.agentScope.launch {
                        delay(50)
                        client.notify(SessionUpdate.ToolCall(ToolCallId(LATE_CALL), "Edit a file", kind = kind, status = ToolCallStatus.PENDING, locations = listOf(ToolCallLocation(WRITTEN_FILE))))
                        client.notify(SessionUpdate.ToolCallUpdate(ToolCallId(LATE_CALL), status = ToolCallStatus.COMPLETED))
                        client.notify(SessionUpdate.ToolCallUpdate(ToolCallId(LATE_CALL), title = "Edited a file"))
                    }
                }
            }
            emit(Event.PromptResponseEvent(PromptResponse(StopReason.END_TURN)))
        }
    }

    companion object {
        const val HISTORY = "history"
        const val LATER = "later"
        const val WRITTEN_FILE = "Notes.kt"
        const val LATE_CALL = "late-1"
        const val MODEL = "model"
        const val REFUSED_MODEL = "refused"
        const val SLOW_MODEL = "slow"
        const val SLOW_MODEL_DELAY = 500L

        /**
         * How long after its message a turn fails, as a real agent's does once the model answered: the SDK drops what it
         * hasn't delivered yet when the error comes.
         */
        const val ERROR_DELAY = 100L
        const val COMPACT = "compact"
        const val AGENT_LOGIN = "fake-login"
        const val TERMINAL_LOGIN = "fake-terminal-login"
        private const val STOP_METHOD = "session/cancel"
        private val sessionCount = AtomicInteger()

        fun message(text: String) = SessionUpdate.AgentMessageChunk(ContentBlock.Text(text))
    }
}
