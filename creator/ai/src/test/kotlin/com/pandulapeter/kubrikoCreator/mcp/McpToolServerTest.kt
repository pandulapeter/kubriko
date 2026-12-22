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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.AiStepOrigin
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandRegistry
import com.pandulapeter.kubrikoCreator.commands.FakeProjectRunner
import com.pandulapeter.kubrikoCreator.commands.GameStep
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.context.FileGuide
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.sse.SSE
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.modelcontextprotocol.kotlin.sdk.client.Client
import io.modelcontextprotocol.kotlin.sdk.client.ClientOptions
import io.modelcontextprotocol.kotlin.sdk.client.StreamableHttpClientTransport
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.ClientCapabilities
import io.modelcontextprotocol.kotlin.sdk.types.ImageContent
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.ListRootsRequest
import io.modelcontextprotocol.kotlin.sdk.types.ListRootsResult
import io.modelcontextprotocol.kotlin.sdk.types.Method
import io.modelcontextprotocol.kotlin.sdk.types.Root
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class McpToolServerTest {
    private val token = "secret-token"
    private val httpClient = HttpClient(CIO) { install(SSE) }
    private var server: McpToolServer? = null

    @AfterTest
    fun tearDown() {
        server?.stop()
        httpClient.close()
    }

    private suspend fun TestScope.start(executor: CommandExecutor?): Int = start { executor }

    private suspend fun TestScope.start(
        token: String? = this@McpToolServerTest.token,
        executor: () -> CommandExecutor?,
    ): Int {
        val started = McpToolServer(executor, Dispatchers.Default, version = "1.0.0", tools = CommandRegistry.editor.everyCommand)
        server = started
        return withContext(Dispatchers.IO) { started.start(port = 0, token = token) }
    }

    private suspend fun <T> connected(port: Int, path: String = "/mcp", token: String = this.token, roots: List<File>? = null, block: suspend Client.() -> T): T = withContext(Dispatchers.IO) {
        val capabilities = ClientCapabilities(roots = roots?.let { ClientCapabilities.Roots(listChanged = true) })
        val client = Client(Implementation(name = "test", version = "1.0.0"), ClientOptions(capabilities = capabilities))
        roots?.forEach { client.addRoot(uriOf(it), it.name) }
        client.connect(StreamableHttpClientTransport(httpClient, "http://127.0.0.1:$port$path") { header(HttpHeaders.Authorization, "Bearer $token") })
        try {
            client.block()
        } finally {
            client.close()
        }
    }

    @Test
    fun aServerStoppedWhileStartingStopsListening() = runBlocking(Dispatchers.IO) {
        withTimeout(10.seconds) {
            val port = ServerSocket(0).use { it.localPort }
            val isStarting = CompletableDeferred<Unit>()
            val gate = CompletableDeferred<Unit>()
            val started = McpToolServer(
                executor = { null },
                callDispatcher = Dispatchers.Default,
                version = "1.0.0",
                beforeEngineStart = {
                    isStarting.complete(Unit)
                    gate.await()
                },
            )
            server = started
            val starting = async { runCatching { started.start(port, token) } }
            isStarting.await()
            started.stop()
            gate.complete(Unit)
            assertIs<IOException>(starting.await().exceptionOrNull())
            ServerSocket(port, 1, InetAddress.getByName(McpToolServer.HOST)).close()
        }
    }

    @Test
    fun everyCommandIsListedAsAToolWithItsSchemaAndHints() = runTest {
        val port = start(executor = null)
        val tools = connected(port) { listTools().tools }
        assertEquals(CommandRegistry.editor.everyCommand.map { it.name }, tools.map { it.name })
        val discard = tools.single { it.name == "discard_changes" }
        assertEquals(true, discard.annotations?.destructiveHint)
        assertEquals(false, discard.annotations?.readOnlyHint)
        assertEquals(true, tools.single { it.name == "read_console" }.annotations?.readOnlyHint)
        assertEquals(JsonPrimitive(true), tools.single { it.name == "start_game" }.meta?.get("anthropic/alwaysLoad"))
        assertNull(tools.single { it.name == "delete_actor_type" }.meta?.get("anthropic/alwaysLoad"))
        val delete = tools.single { it.name == "delete_actor_type" }
        assertEquals(listOf("actorType"), delete.inputSchema.required)
        assertTrue("actorType" in delete.inputSchema.properties.orEmpty())
    }

    @Test
    fun clientsAreToldWhereTheGuideIsWhichTheyFindInTheProject() = runTest {
        val executor = CommandExecutor(commandContext(), testScope())
        val port = start(executor)
        val instructions = connected(port) { serverInstructions }.orEmpty()
        val guide = "${FileGuide.FOLDER}/README.md"
        assertContains(instructions, guide)
        assertTrue(File(executor.context.project.rootDirectory, guide).isFile)
    }

    @Test
    fun clientsAreToldToKeepTheProjectOrganizedWithToolsThatExist() = runTest {
        val instructions = connected(start(executor = null)) { serverInstructions }.orEmpty()
        assertContains(instructions, "Keep the project organized")
        val named = Regex("\\b[a-z]+(?:_[a-z]+)+\\b").findAll(instructions).map { it.value }.toSet()
        assertTrue("rename_folder" in named)
        assertEquals(emptySet(), named - CommandRegistry.editor.tools.map { it.name }.toSet())
    }

    @Test
    fun aProjectOpenedAfterTheClientConnectedGetsTheGuideWithTheFirstToolCall() = runTest {
        var executor: CommandExecutor? = null
        val port = start { executor }
        val opened = CommandExecutor(commandContext(), testScope())
        val guide = File(opened.context.project.rootDirectory, "${FileGuide.FOLDER}/README.md")
        connected(port) {
            executor = opened
            assertTrue(!guide.exists())
            callTool("read_console", emptyMap())
        }
        assertTrue(guide.isFile)
    }

    @Test
    fun aGuideDeletedWhileTheClientIsConnectedIsWrittenAgainWithTheNextToolCall() = runTest {
        val executor = CommandExecutor(commandContext(), testScope())
        val folder = File(executor.context.project.rootDirectory, FileGuide.FOLDER)
        connected(start(executor)) {
            callTool("read_console", emptyMap())
            assertTrue(folder.deleteRecursively())
            callTool("read_console", emptyMap())
        }
        assertEquals(FileGuide.pages.keys + ".gitignore", folder.list().orEmpty().toSet())
    }

    @Test
    fun aToolCallNeverBringsBackAProjectFolderThatIsGone() = runTest {
        val executor = CommandExecutor(commandContext(), testScope())
        val root = executor.context.project.rootDirectory
        connected(start(executor)) {
            assertTrue(root.deleteRecursively())
            callTool("read_console", emptyMap())
        }
        assertTrue(!root.exists())
    }

    @Test
    fun toolCallsChangeTheOpenProjectAndCanBeUndone() = runTest {
        val context = commandContext()
        val executor = CommandExecutor(context, testScope())
        val port = start(executor)
        val result = connected(port) { callTool("create_actor_type", mapOf("name" to "Ball", "shape" to "rectangle")) }
        assertEquals(false, result.isError)
        assertEquals("""{"revision":1,"changed":"create_actor_type at Ball"}""", (result.content.single() as TextContent).text)
        assertEquals(listOf("Ball"), context.blockTypes!!.actorTypes.value.map { it.name })
        executor.step(isUndo = true)
        assertTrue(context.blockTypes!!.actorTypes.value.isEmpty())
    }

    @Test
    fun readToolsReturnJson() = runTest {
        val port = start(CommandExecutor(commandContext(console = listOf(ConsoleEntry.Log("Hello", source = "Game", isImportant = false))), testScope()))
        val result = connected(port) { callTool("read_console", emptyMap()) }
        assertEquals(Json.parseToJsonElement("""[{"kind":"log","text":"Hello","source":"Game"}]"""), Json.parseToJsonElement((result.content.single() as TextContent).text))
    }

    @Test
    fun eachStepNamesTheClientThatMadeIt() = runTest {
        val executor = CommandExecutor(commandContext(ActorTypeDefinition("Ball")), testScope())
        val started = start(executor)
        connected(started) { callTool("read_console", emptyMap()) }
        assertEquals("test", executor.aiSteps.value.single().clientName)
    }

    @Test
    fun rejectionsAreErrorsInPlainWordsAndEveryCallIsLogged() = runTest {
        val started = start(CommandExecutor(commandContext(ActorTypeDefinition("Ball")), testScope()))
        val result = connected(started) { callTool("create_actor_type", mapOf("name" to "Ball")) }
        assertEquals(true, result.isError)
        assertEquals("There's already an Actor type, a Manager type, or a custom Event with that name.", (result.content.single() as TextContent).text)
        val logged = server!!.calls.value.single()
        assertEquals("create_actor_type", logged.toolName)
        assertEquals("""{"name":"Ball"}""", logged.arguments)
        assertTrue(logged.isError)
    }

    @Test
    fun rejectionsReadAsTheirEnglishWithTheirArguments() = runTest {
        val started = start(CommandExecutor(commandContext(ActorTypeDefinition("Ball")), testScope()))
        val result = connected(started) { callTool("delete_actor_type", mapOf("actorType" to "Rock")) }
        assertEquals(true, result.isError)
        assertEquals("There's no Actor type called Rock.", (result.content.single() as TextContent).text)
    }

    @Test
    fun internalErrorsSayWhatWentWrongAndAreLogged() = runTest {
        var isConnected = false
        val port = start { if (isConnected) throw NoClassDefFoundError("com/example/Missing") else null }
        val result = connected(port) {
            isConnected = true
            callTool("read_console", emptyMap())
        }
        assertEquals(true, result.isError)
        assertEquals(
            "Kubriko Creator ran into an internal error, so nothing was done: java.lang.NoClassDefFoundError: com/example/Missing. This is a problem in Kubriko Creator, not in the request.",
            (result.content.single() as TextContent).text,
        )
        assertTrue(server!!.calls.value.single().isError)
    }

    @Test
    fun theLogKeepsOnlyTheStartOfLongResults() {
        val call = McpToolCall.of("read_console", "{}", "x".repeat(10_000), isError = false)
        assertEquals("x".repeat(McpToolCall.PREVIEW_LENGTH) + "…", call.result)
    }

    @Test
    fun withoutAnOpenProjectToolsSaySo() = runTest {
        val port = start(executor = null)
        val result = connected(port) { callTool("read_console", emptyMap()) }
        assertEquals(true, result.isError)
        assertEquals("No project is open in Kubriko Creator.", (result.content.single() as TextContent).text)
    }

    @Test
    fun requestsWithoutTheTokenAreRefused() = runTest {
        val port = start(executor = null)
        val statuses = withContext(Dispatchers.IO) {
            listOf(null, "Bearer wrong", "Bearer $token-and-more").map { authorization ->
                httpClient.post("http://127.0.0.1:$port/mcp") {
                    authorization?.let { header(HttpHeaders.Authorization, it) }
                    contentType(ContentType.Application.Json)
                    setBody("""{"jsonrpc":"2.0","id":1,"method":"tools/list"}""")
                }.status
            }
        }
        assertEquals(List(3) { HttpStatusCode.Unauthorized }, statuses)
    }

    @Test
    fun clientsThatCantSendHeadersCanPassTheTokenInTheUrl() = runTest {
        val port = start(executor = null)
        val tools = withContext(Dispatchers.IO) {
            val client = Client(Implementation(name = "test", version = "1.0.0"))
            client.connect(StreamableHttpClientTransport(httpClient, "http://127.0.0.1:$port/mcp?token=$token"))
            try {
                client.listTools().tools
            } finally {
                client.close()
            }
        }
        assertEquals(CommandRegistry.editor.everyCommand.size, tools.size)
    }

    @Test
    fun screenshotsComeBackAsImages() = runTest {
        val runner = FakeProjectRunner(step = GameStep.Done(console = emptyList(), png = byteArrayOf(1, 2, 3)))
        val port = start(CommandExecutor(commandContext(runner = runner), testScope()))
        val result = connected(port) { callTool("take_screenshot", emptyMap()) }
        val image = result.content.filterIsInstance<ImageContent>().single()
        assertEquals("image/png", image.mimeType)
        assertEquals(listOf<Byte>(1, 2, 3), Base64.getDecoder().decode(image.data).toList())
    }

    @Test
    fun stoppingFreesThePort() = runTest {
        val port = start(executor = null)
        server!!.stop()
        assertNull(runCatching { connected(port) { listTools() } }.getOrNull())
        assertEquals(port, withContext(Dispatchers.IO) { server!!.start(port = port, token = token) })
    }

    private suspend fun status(port: Int, path: String, token: String) = withContext(Dispatchers.IO) {
        httpClient.post("http://127.0.0.1:$port$path") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody("""{"jsonrpc":"2.0","id":1,"method":"tools/list"}""")
        }.status
    }

    @Test
    fun conversationsReachTheToolsOnlyWithTheirOwnTokenUntilClosed() = runTest {
        val port = start(executor = null)
        val first = server!!.openConversation()
        val second = server!!.openConversation()
        assertEquals("/mcp/conversations/${first.id}", first.path)
        assertEquals(CommandRegistry.editor.everyCommand.size, connected(port, first.path, first.token) { listTools().tools.size })
        assertEquals(HttpStatusCode.Unauthorized, status(port, first.path, second.token))
        assertEquals(HttpStatusCode.Unauthorized, status(port, first.path, token))
        assertEquals(HttpStatusCode.Unauthorized, status(port, "/mcp", first.token))
        server!!.closeConversation(first.id)
        assertEquals(HttpStatusCode.Unauthorized, status(port, first.path, first.token))
        assertEquals(CommandRegistry.editor.everyCommand.size, connected(port, second.path, second.token) { listTools().tools.size })
    }

    @Test
    fun withoutATokenOnlyConversationsAreServed() = runTest {
        val port = start(token = null, executor = { null })
        val conversation = server!!.openConversation()
        assertEquals(HttpStatusCode.Unauthorized, status(port, "/mcp", ""))
        val result = connected(port, conversation.path, conversation.token) { callTool("read_console", emptyMap()) }
        assertEquals("No project is open in Kubriko Creator.", (result.content.single() as TextContent).text)
    }

    @Test
    fun conversationsCallsAreStepsThatNameTheConversationAndTheClientsOwnId() = runTest {
        val executor = CommandExecutor(commandContext(), testScope())
        val port = start(executor)
        val conversation = server!!.openConversation()
        connected(port, conversation.path, conversation.token) {
            callTool("read_console", emptyMap(), meta = mapOf("claudecode/toolUseId" to "toolu_1"))
            callTool("read_console", emptyMap())
        }
        connected(port) { callTool("read_console", emptyMap()) }
        assertEquals(
            listOf(AiStepOrigin(conversation.id, "toolu_1"), AiStepOrigin(conversation.id), null),
            executor.aiSteps.value.map { it.origin },
        )
    }

    @Test
    fun aClientInAnotherFolderIsToldWhichProjectIsOpen() = runTest {
        val executor = CommandExecutor(commandContext(), testScope())
        val project = executor.context.project.rootDirectory
        val elsewhere = File(project.parentFile, "${project.name}-elsewhere")
        val result = connected(start(executor), roots = listOf(elsewhere)) { callTool("create_actor_type", mapOf("name" to "Ball", "shape" to "rectangle")) }
        assertEquals(true, result.isError)
        assertEquals(
            "Kubriko Creator has the project at $project open, not this client's folder ($elsewhere), so nothing was done. Open that project in Kubriko Creator, or work in its folder.",
            text(result),
        )
        assertEquals(emptyList(), executor.context.blockTypes!!.actorTypes.value)
    }

    @Test
    fun aClientInsideTheProjectWorks() = runTest {
        val executor = CommandExecutor(commandContext(), testScope())
        val project = executor.context.project.rootDirectory
        val port = start(executor)
        listOf(project, File(project, "app"), project.parentFile).forEach { folder ->
            assertEquals(false, connected(port, roots = listOf(folder)) { callTool("read_console", emptyMap()) }.isError, "Refused in $folder.")
        }
        val elsewhere = File(project.parentFile, "${project.name}-elsewhere")
        assertEquals(false, connected(port, roots = listOf(elsewhere, project)) { callTool("read_console", emptyMap()) }.isError)
    }

    @Test
    fun aClientWithoutRootsWorksOnTheOpenProject() = runTest {
        val port = start(CommandExecutor(commandContext(), testScope()))
        assertEquals(false, connected(port) { callTool("read_console", emptyMap()) }.isError)
        assertEquals(false, connected(port, roots = emptyList()) { callTool("read_console", emptyMap()) }.isError)
    }

    @Test
    fun aClientIsAskedForItsFoldersOncePerProjectAndAgainWhenTheyChange() = runTest {
        var executor = CommandExecutor(commandContext(), testScope())
        val project = executor.context.project.rootDirectory
        val asked = AtomicInteger()
        var folder = project
        connected(start { executor }, roots = emptyList()) {
            setRequestHandler<ListRootsRequest>(Method.Defined.RootsList) { _, _ ->
                asked.incrementAndGet()
                ListRootsResult(listOf(Root(uriOf(folder))))
            }
            assertEquals(false, callTool("read_console", emptyMap()).isError)
            val askedAtFirst = asked.get()
            assertEquals(false, callTool("read_console", emptyMap()).isError)
            assertEquals(askedAtFirst, asked.get())
            folder = File(project.parentFile, "${project.name}-elsewhere")
            sendRootsListChanged()
            // The server answers a notification before it handles it.
            withTimeout(10.seconds) { while (callTool("read_console", emptyMap()).isError != true) yield() }
            executor = CommandExecutor(commandContext(rootDirectory = folder.apply { mkdirs() }), testScope())
            assertEquals(false, callTool("read_console", emptyMap()).isError)
        }
    }

    @Test
    fun aClientThatDoesntAnswerWhereItWorksGoesOn() = runTest {
        val executor = CommandExecutor(commandContext(), testScope())
        connected(start(executor), roots = emptyList()) {
            setRequestHandler<ListRootsRequest>(Method.Defined.RootsList) { _, _ -> error("No folders today.") }
            assertEquals(false, callTool("read_console", emptyMap()).isError)
        }
    }

    @Test
    fun aProjectOpenedWhileTheClientIsAskedIsLeftAlone() = runTest {
        var executor = CommandExecutor(commandContext(), testScope())
        val project = executor.context.project.rootDirectory
        val result = connected(start { executor }, roots = emptyList()) {
            setRequestHandler<ListRootsRequest>(Method.Defined.RootsList) { _, _ ->
                executor = CommandExecutor(commandContext(), testScope())
                ListRootsResult(listOf(Root(uriOf(project))))
            }
            callTool("create_actor_type", mapOf("name" to "Ball", "shape" to "rectangle"))
        }
        assertEquals("Another project was opened in Kubriko Creator meanwhile, so nothing was done. Call the tool again.", text(result))
        assertEquals(emptyList(), executor.context.blockTypes!!.actorTypes.value)
    }

    private fun uriOf(folder: File) = folder.toURI().toString().replaceFirst("file:/", "file:///")

    private fun text(result: CallToolResult) = (result.content.first() as TextContent).text
}
