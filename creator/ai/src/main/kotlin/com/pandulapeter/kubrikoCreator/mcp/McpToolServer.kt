/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.mcp

import com.pandulapeter.kubrikoCreator.commands.AiStepOrigin
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandRegistry
import com.pandulapeter.kubrikoCreator.commands.ToolDefinition
import com.pandulapeter.kubrikoCreator.context.FileGuide
import com.pandulapeter.kubrikoCreator.foundation.englishWith
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.path
import io.ktor.server.response.respond
import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.server.ServerOptions
import io.modelcontextprotocol.kotlin.sdk.server.mcpStreamableHttp
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.ImageContent
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.ServerCapabilities
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import io.modelcontextprotocol.kotlin.sdk.types.ToolAnnotations
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Serves the command registry as MCP tools over Streamable HTTP on localhost, so that AI clients (Claude Code, for
 * example) can work on the open project with the same validated commands the user has. Every request needs the
 * token, as a bearer token or, for clients that can't send headers, as the [TOKEN_PARAMETER] query parameter.
 *
 * The assistant's conversations each reach the tools at an address of their own ([openConversation]), with a token of
 * their own that stops working once the conversation is closed.
 *
 * An outside client that says which folders it works in (its MCP roots) is refused while the open project isn't among them
 * ([ClientRoots]).
 *
 * @param executor The command executor of the open project, or null if none is open.
 * @param callDispatcher Where tool calls run: the main thread, which the command history is confined to.
 * @param ioDispatcher Where the guide is written into a project a tool call works on.
 * @param beforeEngineStart Runs right before the engine starts listening; tests use it to stop the server meanwhile.
 */
public class McpToolServer(
    private val executor: () -> CommandExecutor?,
    private val callDispatcher: CoroutineDispatcher,
    private val version: String,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val tools: List<ToolDefinition> = CommandRegistry.editor.tools,
    private val beforeEngineStart: suspend () -> Unit = {},
) {
    private val _calls = MutableStateFlow(emptyList<McpToolCall>())

    /**
     * The tool calls made since Kubriko Creator started, oldest first.
     */
    internal val calls = _calls.asStateFlow()
    private val lifecycle = Any()
    private var generation = 0
    private var server: EmbeddedServer<*, *>? = null
    private val conversationTokens = ConcurrentHashMap<String, ByteArray>()
    private val projectsWithGuide = ConcurrentHashMap.newKeySet<File>()

    /**
     * An address of the tools for one conversation of the assistant.
     *
     * @param path Where the conversation reaches the tools, on the server's port.
     */
    internal data class Conversation(
        val id: String,
        val path: String,
        val token: String,
    )

    /**
     * Starts serving on [port] (0 picks a free one), replacing the server that ran before.
     *
     * @param token What outside clients need at [PATH], or null if only the assistant's conversations are served.
     * @return The port the server listens on.
     * @throws java.io.IOException If the port can't be used, or [stop] was called while the server started.
     */
    internal suspend fun start(port: Int, token: String?): Int {
        stop()
        // Binding first keeps a taken port from failing inside the engine's own coroutines, which only report it as uncaught.
        if (port != 0) ServerSocket(port, 1, InetAddress.getByName(HOST)).close()
        val expectedToken = token?.toByteArray()
        val started = embeddedServer(CIO, host = HOST, port = port) {
            intercept(ApplicationCallPipeline.Plugins) {
                val path = call.request.path()
                val expected = if (path.startsWith("$CONVERSATIONS_PATH/")) {
                    conversationTokens[path.removePrefix("$CONVERSATIONS_PATH/").substringBefore('/')]
                } else {
                    expectedToken
                }
                if (expected == null || !isAuthorized(call.request.headers[HttpHeaders.Authorization], call.request.queryParameters[TOKEN_PARAMETER], expected)) {
                    call.respond(HttpStatusCode.Unauthorized)
                    finish()
                }
            }
            if (token != null) mcpStreamableHttp(path = PATH) { createServer() }
            mcpStreamableHttp(path = "$CONVERSATIONS_PATH/{$CONVERSATION_PARAMETER}") { createServer(conversationId = call.parameters[CONVERSATION_PARAMETER]) }
        }
        val own = synchronized(lifecycle) {
            server = started
            ++generation
        }
        try {
            beforeEngineStart()
            started.startSuspend(wait = false)
        } catch (exception: CancellationException) {
            // The CIO engine reports a port it can't bind, and starting after a stop(), as a cancellation.
            val isStopped = isStoppedSince(own)
            stop()
            currentCoroutineContext().ensureActive()
            if (isStopped) throw stoppedWhileStarting()
            throw generateSequence<Throwable>(exception) { it.cause }.filterIsInstance<IOException>().firstOrNull() ?: exception
        }
        if (isStoppedSince(own)) {
            started.stop(gracePeriodMillis = 0, timeoutMillis = 1_000)
            throw stoppedWhileStarting()
        }
        return started.engine.resolvedConnectors().first().port
    }

    private fun isStoppedSince(generation: Int) = synchronized(lifecycle) { this.generation != generation }

    private fun stoppedWhileStarting() = IOException("The server was stopped while it started.")

    /**
     * Stops serving, from any thread; a [start] running meanwhile then stops the server it starts as well.
     */
    internal fun stop() {
        val stopped = synchronized(lifecycle) {
            generation++
            server.also { server = null }
        }
        stopped?.stop(gracePeriodMillis = 0, timeoutMillis = 1_000)
    }

    /**
     * Opens an address of the tools for one conversation of the assistant, valid until [closeConversation].
     */
    internal fun openConversation(): Conversation {
        val id = UUID.randomUUID().toString()
        val token = randomToken()
        conversationTokens[id] = token.toByteArray()
        return Conversation(id = id, path = "$CONVERSATIONS_PATH/$id", token = token)
    }

    /**
     * Turns the tools of the conversation with [id] off.
     */
    internal fun closeConversation(id: String) {
        conversationTokens.remove(id)
    }

    private fun isAuthorized(authorization: String?, queryToken: String?, expectedToken: ByteArray) =
        MessageDigest.isEqual(authorization.orEmpty().toByteArray(), "Bearer ".toByteArray() + expectedToken) ||
            MessageDigest.isEqual(queryToken.orEmpty().toByteArray(), expectedToken)

    private fun guidedRootOf(executor: CommandExecutor?) = executor?.context?.takeIf { it.blockTypes != null }?.project?.rootDirectory

    /**
     * Writes the guide ([FileGuide]) the instructions name into the project at [rootDirectory], once per project, since its
     * pages only change with Creator, and again when a page is gone (the folder is ignored by git, so cleaning the
     * project deletes it). Without it, agents still have the files themselves to go by.
     */
    private fun writeGuide(rootDirectory: File) {
        if (rootDirectory in projectsWithGuide && FileGuide.isWritten(rootDirectory)) return
        try {
            FileGuide.write(rootDirectory)
            projectsWithGuide += rootDirectory
        } catch (_: IOException) {
        }
    }

    private fun createServer(conversationId: String? = null) = Server(
        serverInfo = Implementation(name = SERVER_NAME, version = version),
        options = ServerOptions(capabilities = ServerCapabilities(tools = ServerCapabilities.Tools(listChanged = false))),
        instructions = INSTRUCTIONS,
    ) {
        guidedRootOf(executor())?.let(::writeGuide)
        val server = this
        val clientRoots = ConcurrentHashMap<String, ClientRoots>()
        this@McpToolServer.tools.forEach { tool ->
            addTool(
                name = tool.name,
                description = tool.description,
                inputSchema = ToolSchema(
                    properties = tool.inputSchema["properties"]?.jsonObject,
                    required = tool.inputSchema["required"]?.jsonArray?.map { it.jsonPrimitive.content },
                ),
                toolAnnotations = ToolAnnotations(readOnlyHint = tool.isReadOnly, destructiveHint = tool.isDestructive, openWorldHint = false),
                meta = alwaysLoadedMeta.takeIf { tool.isAlwaysLoaded },
            ) { request ->
                val origin = conversationId?.let { AiStepOrigin(conversationId = it, toolCallId = (request.meta?.json?.get(TOOL_USE_ID_META) as? JsonPrimitive)?.contentOrNull) }
                val session = server.sessions[sessionId]
                // The assistant's conversations are opened in the open project's folder, so only outside clients are asked.
                val roots = session?.takeIf { conversationId == null }?.let { clientRoots.computeIfAbsent(sessionId) { _ -> ClientRoots(session, ioDispatcher) } }
                runTool(tool.name, request.arguments ?: JsonObject(emptyMap()), origin, session?.clientVersion?.name, roots)
            }
        }
    }

    private suspend fun runTool(toolName: String, arguments: JsonObject, origin: AiStepOrigin?, clientName: String?, clientRoots: ClientRoots?): CallToolResult {
        var isProjectChanged = false
        val outcome = try {
            val project = withContext(callDispatcher) { executor()?.context?.project?.rootDirectory }
            val foldersElsewhere = project?.let { clientRoots?.foldersElsewhere(it) }.orEmpty()
            if (foldersElsewhere.isNotEmpty()) {
                return result(toolName, arguments, WRONG_FOLDER.format(project, foldersElsewhere.joinToString()), isError = true)
            }
            withContext(callDispatcher) { guidedRootOf(executor()) }?.let { withContext(ioDispatcher) { writeGuide(it) } }
            withContext(callDispatcher) {
                val executor = executor()
                // Asking the client for its folders can take seconds, in which the user may open another project.
                isProjectChanged = clientRoots != null && executor != null && executor.context.project.rootDirectory != project
                if (isProjectChanged) null else executor?.call(toolName, arguments, origin, clientName)
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (throwable: Throwable) {
            // Left to the SDK, the client would only see the message, which for a missing class is just its name.
            return result(toolName, arguments, INTERNAL_ERROR.format(throwable.toString()), isError = true)
        }
        val (result, isError) = when (outcome) {
            null -> (if (isProjectChanged) PROJECT_CHANGED else NO_PROJECT) to true
            is CommandOutcome.Success -> when (val result = outcome.result) {
                JsonNull -> DONE
                is JsonPrimitive if result.isString -> result.content
                else -> result.toString()
            } to false
            is CommandOutcome.Rejected -> outcome.rejection.reason.englishWith(outcome.rejection.arguments) to true
        }
        return result(toolName, arguments, result, isError, image = (outcome as? CommandOutcome.Success)?.image)
    }

    private fun result(toolName: String, arguments: JsonObject, text: String, isError: Boolean, image: ByteArray? = null): CallToolResult {
        _calls.update { (it + McpToolCall.of(toolName, arguments.toString(), text, isError)).takeLast(LOG_SIZE) }
        return CallToolResult(
            content = listOfNotNull(TextContent(text), image?.let { ImageContent(data = Base64.getEncoder().encodeToString(it), mimeType = "image/png") }),
            isError = isError,
        )
    }

    internal companion object {
        internal const val HOST = "127.0.0.1"
        internal const val PATH = "/mcp"
        internal const val CONVERSATIONS_PATH = "$PATH/conversations"
        private const val CONVERSATION_PARAMETER = "conversation"

        /**
         * The `_meta` that keeps a tool's schema loaded in a client that otherwise loads them only when the model looks
         * one up (Claude Code's tool search, which reads `anthropic/alwaysLoad`), so the tools nearly every conversation
         * uses cost no extra round trip.
         */
        private val alwaysLoadedMeta = buildJsonObject { put("anthropic/alwaysLoad", true) }

        /**
         * Where Claude Code puts the ID of its tool use in a call's `_meta`, which is also the ID of the ACP tool call.
         */
        private const val TOOL_USE_ID_META = "claudecode/toolUseId"

        internal const val TOKEN_PARAMETER = "token"
        internal const val SERVER_NAME = "kubriko-creator"

        /**
         * The `mcp-remote` that clients without HTTP MCP reach the tools through: an exact version, bumped deliberately
         * after reading its changes, since it runs with the token in its environment.
         */
        internal const val MCP_REMOTE = "mcp-remote@0.15.2"
        private const val LOG_SIZE = 200
        private const val INTERNAL_ERROR = "Kubriko Creator ran into an internal error, so nothing was done: %1\$s. This is a problem in Kubriko Creator, not in the request."
        private const val NO_PROJECT = "No project is open in Kubriko Creator."
        private const val PROJECT_CHANGED = "Another project was opened in Kubriko Creator meanwhile, so nothing was done. Call the tool again."
        private const val WRONG_FOLDER = "Kubriko Creator has the project at %1\$s open, not this client's folder (%2\$s), so nothing was done. Open that project in Kubriko Creator, or work in its folder."
        private const val DONE = "Done."
        internal val INSTRUCTIONS = """
            Kubriko Creator edits games made with Kubriko, a 2D game engine for Kotlin. Actor types and Manager types are built
            from Events (when something happens) and Blocks (what happens then), kept as JSON in .kubriko/, and Kubriko Creator
            generates Kotlin from them. Work on the project's files with your own tools; the editor follows. Before editing a file
            in .kubriko/ or a Scene, read ${FileGuide.FOLDER}/README.md, which says which page has what: the format is strict. After
            editing them, call check_project and fix what it lists. Rename and delete whatever has a name with the rename and delete
            tools rather than in the files, since they change everything that names it too, and ask find_usages what does. Try changes in the game with start_game, press_keys, take_screenshot, and stop_game, with
            several moves in one press_keys. Keep the project organized as part of every change, never as something to be asked
            for: Actor types, Manager types, custom Events, Scenes, pages, sprites, fonts, sounds, and music go in folders named
            for what they are for in the game (enemies, levels/world-1) once a group holds more than a handful, and are named like their
            neighbors. File each new thing in its folder, split a folder that grows past a dozen or so, and move what is
            misplaced (a type or custom Event by moving its file, and a Scene, a page, a file, or a whole folder with rename). When a group you work in is cluttered, tidy it in the same plan, saying what
            moves where.
        """.trimIndent().replace("\n", " ")
    }
}
