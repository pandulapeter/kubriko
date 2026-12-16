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

import com.agentclientprotocol.model.AgentCapabilities
import com.agentclientprotocol.model.McpServer
import com.agentclientprotocol.model.SessionId
import com.agentclientprotocol.model.SessionUpdate
import com.pandulapeter.kubrikoCreator.mcp.McpToolServer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

/**
 * The in-app assistant: an [agent] whose conversations each reach Kubriko Creator's tools at an address of their own on
 * [toolServer], which the assistant starts on a free port the first time it is needed, whatever the AI connection panel's
 * switch says. Closing a conversation turns its tools off.
 *
 * @param toolServer A server of its own, not the one outside clients connect to.
 * @param profile What the agent gets beyond the fallbacks chosen from its `initialize` answer.
 * @param systemPrompt What a conversation is told when it starts or is continued, given what it is told about the project
 *   and whether it is continued.
 * @param isReadOnly Whether the open project may not be changed (a newer Kubriko Creator saved it).
 * @param npx Runs `mcp-remote` for an agent that takes no HTTP MCP servers.
 */
public class Assistant(
    private val agent: AcpAgent,
    private val toolServer: McpToolServer,
    private val ioDispatcher: CoroutineDispatcher,
    private val profile: AgentProfile = AgentProfile.fallback,
    private val systemPrompt: (projectContext: String?, isResumed: Boolean) -> String? = { _, _ -> null },
    private val npx: File? = null,
    private val isReadOnly: () -> Boolean = { false },
) : AutoCloseable {
    private val serverStart = Mutex()
    private var port: Int? = null

    @Volatile
    private var isClosed = false
    private val toolConversations = ConcurrentHashMap<AgentConversation, String>()
    internal val authStatus get() = agent.authStatus
    internal val signInMethods get() = agent.signInMethods
    internal val capabilities get() = agent.capabilities

    /**
     * Whether the agent forgets the conversations closed, so that they can be continued later in the same run; otherwise
     * the agent's own client keeps their IDs taken until the agent starts again.
     */
    internal val canCloseConversations get() = agent.capabilities.value?.sessionCapabilities?.close != null

    /**
     * Signs in with [method], which the agent runs by itself.
     *
     * @throws AgentStartException If the agent couldn't be started.
     */
    internal suspend fun authenticate(method: SignInMethod) = agent.authenticate(method.id)

    /**
     * Starts a conversation about the project in [projectDirectory].
     *
     * @param projectContext What the conversation is told about the project at its start: its digest.
     * @param rules What this conversation alone is told after that, such as the writers' room's
     *   ([AssistantSystemPrompt.WRITERS_ROOM]).
     * @throws AgentStartException If the agent couldn't be started.
     * @throws java.io.IOException If the tools couldn't be served.
     */
    internal suspend fun newConversation(
        projectDirectory: File,
        permissions: PermissionHandler = PermissionHandler.Reject,
        projectContext: String? = null,
        rules: String? = null,
    ): AgentConversation {
        val prompt = listOfNotNull(systemPrompt(projectContext, false), rules).joinToString("\n\n").ifEmpty { null }
        return withTools(projectDirectory, permissions) { mcpServers, guarded ->
            agent.newConversation(
                workingDirectory = projectDirectory,
                mcpServers = mcpServers,
                opening = { capabilities -> openingOf(capabilities, prompt) },
                permissions = guarded,
            )
        }
    }

    /**
     * Continues the conversation [id] about the project in [projectDirectory], which an earlier run started, handing its
     * history to [onHistory].
     *
     * @param projectContext What the conversation is told about the project as it is now, since the system prompt is no part
     *   of its history. An agent that takes the system prompt as its first prompt's lead text goes on with the one it heard.
     * @param rules As [newConversation]'s.
     * @throws ConversationLostException If the agent can't continue it.
     * @throws AgentStartException If the agent couldn't be started.
     * @throws java.io.IOException If the tools couldn't be served.
     */
    internal suspend fun resumeConversation(
        projectDirectory: File,
        id: String,
        permissions: PermissionHandler = PermissionHandler.Reject,
        onHistory: suspend (SessionUpdate) -> Unit = {},
        projectContext: String? = null,
        rules: String? = null,
    ): AgentConversation = withTools(projectDirectory, permissions) { mcpServers, guarded ->
        val prompt = listOfNotNull(systemPrompt(projectContext, true), rules).joinToString("\n\n").ifEmpty { null }
        agent.resumeConversation(
            id = SessionId(id),
            workingDirectory = projectDirectory,
            mcpServers = mcpServers,
            meta = { capabilities -> openingOf(capabilities, prompt).meta },
            permissions = guarded,
            onHistory = onHistory,
        )
    }

    /**
     * How a conversation hands the agent [systemPrompt]: through its profile's `_meta`, through the `_meta` it advertises
     * taking it in ([AntigravityMeta]), or else as
     * its first prompt's leading text.
     */
    private fun openingOf(capabilities: AgentCapabilities, systemPrompt: String?): ConversationOpening {
        systemPrompt?.let { profile.sessionMeta?.invoke(it) }?.let { return ConversationOpening(meta = it, firstPromptLead = null) }
        val isAppended = systemPrompt != null && AntigravityMeta.isAppendingAdvertised(capabilities)
        return ConversationOpening(
            meta = systemPrompt?.takeIf { isAppended }?.let(AntigravityMeta::meta),
            firstPromptLead = systemPrompt.takeUnless { isAppended },
        )
    }

    /**
     * Opens an address of the tools for the conversation [start] starts in the project's folder, allowing Creator's own
     * tools and the edits Undo puts back, and asking [permissions] about the rest, and closes the address again if starting fails.
     */
    private suspend fun withTools(
        projectDirectory: File,
        permissions: PermissionHandler,
        start: suspend (mcpServers: (AgentCapabilities) -> List<McpServer>, permissions: PermissionHandler) -> AgentConversation,
    ): AgentConversation {
        val edits = withContext(ioDispatcher) { UndoableEdits(projectDirectory, isReadOnly) }
        val port = toolServerPort()
        val tools = toolServer.openConversation()
        val conversation = try {
            start(
                { capabilities -> listOf(ConversationToolServer.of(capabilities, profile, "http://${McpToolServer.HOST}:$port${tools.path}", tools.token, npx)) },
                PermissionHandler.allowingCreatorTools(PermissionHandler.allowingUndoableEdits(edits, ioDispatcher, permissions)),
            )
        } catch (exception: Exception) {
            toolServer.closeConversation(tools.id)
            throw exception
        }
        toolConversations[conversation] = tools.id
        return conversation
    }

    /**
     * The ID of the address at which [conversation] reaches the tools, which its AI steps carry (`AiStepOrigin`).
     */
    internal fun toolsIdOf(conversation: AgentConversation) = toolConversations[conversation]

    /**
     * Ends [conversation] and turns its tools off.
     */
    internal suspend fun closeConversation(conversation: AgentConversation) {
        toolConversations.remove(conversation)?.let(toolServer::closeConversation)
        conversation.close()
    }

    private suspend fun toolServerPort() = serverStart.withLock {
        port ?: run {
            if (isClosed) throw AgentClosedException()
            try {
                withContext(ioDispatcher) { toolServer.start(port = 0, token = null) }
            } catch (exception: IOException) {
                throw if (isClosed) AgentClosedException() else exception
            }.also { port = it }
        }
    }

    /**
     * Ends the agent and stops serving the tools.
     */
    override fun close() {
        isClosed = true
        agent.close()
        toolServer.stop()
    }
}
