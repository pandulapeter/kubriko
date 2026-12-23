/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.mcp.clients

import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.mcp.McpController
import com.pandulapeter.kubrikoCreator.mcp.McpServerState
import com.pandulapeter.kubrikoCreator.mcp.McpSettingsStore
import com.pandulapeter.kubrikoCreator.mcp.McpToolServer
import com.pandulapeter.kubrikoCreator.testing.FakeProcessRunner
import com.pandulapeter.kubrikoCreator.testing.TestPorts
import com.pandulapeter.kubrikoCreator.testing.awaitTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AiClientsControllerTest {
    private val directory = createTempDirectory().toFile()
    private val runner = FakeProcessRunner(installed = mutableSetOf("claude", "codex"))
    private var mcp: McpController? = null

    @AfterTest
    fun tearDown() {
        mcp?.close()
        directory.deleteRecursively()
    }

    private fun TestScope.controller(isAiEnabled: StateFlow<Boolean> = MutableStateFlow(true)): AiClientsController {
        val created = McpController(
            server = McpToolServer(executor = { null }, callDispatcher = Dispatchers.Default, version = "1.0.0"),
            store = McpSettingsStore(File(directory, "mcp.json")),
            scope = testScope(),
            ioDispatcher = Dispatchers.IO,
            isAiEnabled = isAiEnabled,
        )
        created.setPort(TestPorts.shared.next())
        mcp = created
        return AiClientsController(
            mcp = created,
            runner = runner,
            scope = testScope(),
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            configFileOf = ::configFileOf,
        )
    }

    private fun configFileOf(client: AiConfigFileClient) = File(directory, "apps/${client.id}/config.json")

    private fun installApp(client: AiConfigFileClient, configuration: String? = null) = configFileOf(client).run {
        parentFile.mkdirs()
        configuration?.let(::writeText)
    }

    private suspend fun AiClientsController.awaitStatus(client: AiConfigFileClient, expected: AiClientStatus) = withContext(Dispatchers.IO) {
        withTimeout(5_000) { statuses.first { it[client.id] == expected } }
    }

    private fun setup(client: AiClient, command: String = client.defaultCommand) = AiClientSetup(client, command, "personal".takeIf { command != client.defaultCommand })

    private suspend fun AiClientsController.awaitStatus(setup: AiClientSetup, expected: AiClientStatus) = withContext(Dispatchers.IO) {
        withTimeout(5_000) { statuses.first { it[setup.id] == expected } }
    }

    private suspend fun AiClientsController.awaitStatus(client: AiClient, expected: AiClientStatus) = awaitStatus(setup(client), expected)

    @Test
    fun aShellThatDoesntAnswerIsAFailureRatherThanAMissingTool() = runTest {
        runner.isShellHanging = true
        val controller = controller()
        controller.refresh()
        controller.awaitStatus(AiClient.CODEX, AiClientStatus.Failed("It took too long to answer."))
        runner.isShellHanging = false
        controller.refresh()
        controller.awaitStatus(AiClient.CODEX, AiClientStatus.NotConnected)
    }

    @Test
    fun refreshingTellsInstalledToolsApartAndFindsTheConnectedOnes() = runTest {
        runner.registered["codex"] = "mcp add kubriko-creator"
        val controller = controller()
        controller.refresh()
        controller.awaitStatus(AiClient.CLAUDE_CODE, AiClientStatus.NotConnected)
        controller.awaitStatus(AiClient.CODEX, AiClientStatus.Connected)
    }

    @Test
    fun connectingTurnsTheServerOnAndRegistersItInTheTool() = runTest {
        val controller = controller()
        controller.connect(setup(AiClient.CLAUDE_CODE))
        controller.awaitStatus(AiClient.CLAUDE_CODE, AiClientStatus.Connected)
        val settings = mcp!!.settings.value
        assertTrue(settings.isEnabled)
        assertTrue(mcp!!.state.value is McpServerState.Running)
        assertEquals(setOf("claudeCode"), settings.connectedClients)
        assertEquals("claude " + AiClient.CLAUDE_CODE.addArguments(settings).joinToString(" "), runner.calls.single { " add " in it })
    }

    @Test
    fun aFailedConnectionShowsWhatTheToolSaid() = runTest {
        runner.failingOutput = "Use specific commands: claude-personal"
        val controller = controller()
        controller.connect(setup(AiClient.CLAUDE_CODE))
        controller.awaitStatus(AiClient.CLAUDE_CODE, AiClientStatus.Failed("Use specific commands: claude-personal"))
        assertEquals(emptySet(), mcp!!.settings.value.connectedClients)
    }

    @Test
    fun aWrapperThatOnlyPrintsSomethingIsNeitherConnectedNorConnectable() = runTest {
        runner.printingOnly["claude"] = "Use specific commands: claude-flashfood or claude-personal"
        val controller = controller()
        controller.refresh()
        controller.awaitStatus(AiClient.CLAUDE_CODE, AiClientStatus.NotConnected)
        controller.connect(setup(AiClient.CLAUDE_CODE))
        val failed = controller.awaitStatus(AiClient.CLAUDE_CODE, AiClientStatus.Failed("Use specific commands: claude-flashfood or claude-personal " + AiClient.CLAUDE_CODE.addArguments(mcp!!.settings.value).joinToString(" ")))
        assertTrue(failed.isNotEmpty())
        assertEquals(emptySet(), mcp!!.settings.value.connectedClients)
    }

    @Test
    fun aliasesThatRunAToolAreSetupsOfTheirOwnAndAShadowingAliasIsGonePast() = runTest {
        runner.aliases += mapOf(
            "claude" to "echo 'Use specific commands: claude-flashfood or claude-personal'",
            "claude-personal" to "CLAUDE_CONFIG_DIR=~/.claude-personal /opt/homebrew/bin/claude",
            "claude-flashfood" to "CLAUDE_CONFIG_DIR=~/.claude-flashfood /opt/homebrew/bin/claude",
        )
        runner.installed += setOf("claude-personal", "claude-flashfood")
        runner.registered["claude-flashfood"] = "mcp add kubriko-creator"
        val controller = controller()
        controller.refresh()
        val flashfood = AiClientSetup(AiClient.CLAUDE_CODE, "claude-flashfood", "flashfood")
        val personal = AiClientSetup(AiClient.CLAUDE_CODE, "claude-personal", "personal")
        controller.awaitStatus(flashfood, AiClientStatus.Connected)
        controller.awaitStatus(personal, AiClientStatus.NotConnected)
        assertEquals(listOf(AiClientSetup(AiClient.CLAUDE_CODE, "command claude"), flashfood, personal), controller.setups.value.filter { it.client == AiClient.CLAUDE_CODE })
        controller.connect(personal)
        controller.awaitStatus(personal, AiClientStatus.Connected)
        assertEquals(setOf("claudeCode@claude-personal"), mcp!!.settings.value.connectedClients)
        mcp!!.regenerateToken()
        val newToken = mcp!!.settings.value.token
        awaitTrue(description = "the new token was registered") { runner.registered["claude-personal"]?.contains(newToken) == true }
    }

    @Test
    fun disconnectingRemovesItEvenIfItWasAlreadyGone() = runTest {
        val controller = controller()
        controller.connect(setup(AiClient.CODEX))
        controller.awaitStatus(AiClient.CODEX, AiClientStatus.Connected)
        controller.disconnect(setup(AiClient.CODEX))
        controller.awaitStatus(AiClient.CODEX, AiClientStatus.NotConnected)
        controller.disconnect(setup(AiClient.CODEX))
        controller.awaitStatus(AiClient.CODEX, AiClientStatus.NotConnected)
        assertEquals(emptySet(), mcp!!.settings.value.connectedClients)
    }

    @Test
    fun connectedToolsAreConnectedAgainWithANewToken() = runTest {
        val controller = controller()
        controller.connect(setup(AiClient.CODEX))
        controller.awaitStatus(AiClient.CODEX, AiClientStatus.Connected)
        mcp!!.regenerateToken()
        val newToken = mcp!!.settings.value.token
        awaitTrue(description = "the new token was registered") { runner.registered["codex"]?.contains(newToken) == true }
    }

    @Test
    fun aReplacedCommandIsUsedFromThenOn() = runTest {
        runner.installed += "claude-personal"
        val controller = controller()
        controller.setCommand(AiClient.CLAUDE_CODE, "claude-personal")
        controller.awaitStatus(setup(AiClient.CLAUDE_CODE, "claude-personal"), AiClientStatus.NotConnected)
        controller.connect(setup(AiClient.CLAUDE_CODE, "claude-personal"))
        controller.awaitStatus(setup(AiClient.CLAUDE_CODE, "claude-personal"), AiClientStatus.Connected)
        assertTrue("claude-personal" in runner.registered)
    }

    @Test
    fun appsWithConfigurationFilesAreInstalledOnceTheyHaveMadeTheirFolderAndMayNeedAProgram() = runTest {
        installApp(AiConfigFileClient.CURSOR, """{"mcpServers":{"kubriko-creator":{"url":"http://127.0.0.1:7781/mcp"}}}""")
        val controller = controller()
        controller.refresh()
        controller.awaitStatus(AiConfigFileClient.CURSOR, AiClientStatus.Connected)
        controller.awaitStatus(AiConfigFileClient.CLAUDE_DESKTOP, AiClientStatus.NotInstalled)
        installApp(AiConfigFileClient.CLAUDE_DESKTOP)
        controller.refresh()
        controller.awaitStatus(AiConfigFileClient.CLAUDE_DESKTOP, AiClientStatus.NeedsProgram(AiConfigFileClient.CLAUDE_DESKTOP.requiredProgram!!))
        runner.installed += "npx"
        controller.refresh()
        controller.awaitStatus(AiConfigFileClient.CLAUDE_DESKTOP, AiClientStatus.NotConnected)
    }

    @Test
    fun connectingAnAppWritesItsEntryWithTheProgramsPathAndDisconnectingRemovesIt() = runTest {
        val original = "{\n  \"preferences\": {\n    \"menuBarEnabled\": false\n  }\n}\n"
        installApp(AiConfigFileClient.CLAUDE_DESKTOP, original)
        runner.installed += "npx"
        val controller = controller()
        controller.connectConfigFile(AiConfigFileClient.CLAUDE_DESKTOP)
        controller.awaitStatus(AiConfigFileClient.CLAUDE_DESKTOP, AiClientStatus.Connected)
        val settings = mcp!!.settings.value
        assertTrue(settings.isEnabled)
        assertEquals(setOf("claudeDesktop"), settings.connectedClients)
        assertEquals(
            AiConfigFileClient.CLAUDE_DESKTOP.entry(settings, "/opt/tools/bin/npx"),
            McpConfigFile.server(configFileOf(AiConfigFileClient.CLAUDE_DESKTOP), "kubriko-creator"),
        )
        controller.disconnectConfigFile(AiConfigFileClient.CLAUDE_DESKTOP)
        controller.awaitStatus(AiConfigFileClient.CLAUDE_DESKTOP, AiClientStatus.NotConnected)
        assertEquals(original, configFileOf(AiConfigFileClient.CLAUDE_DESKTOP).readText())
        assertEquals(emptySet(), mcp!!.settings.value.connectedClients)
    }

    @Test
    fun connectedAppsGetTheNewTokenInTheirFile() = runTest {
        installApp(AiConfigFileClient.CURSOR)
        val controller = controller()
        controller.connectConfigFile(AiConfigFileClient.CURSOR)
        controller.awaitStatus(AiConfigFileClient.CURSOR, AiClientStatus.Connected)
        mcp!!.regenerateToken()
        val newToken = mcp!!.settings.value.token
        awaitTrue(description = "the new token was written") {
            McpConfigFile.server(configFileOf(AiConfigFileClient.CURSOR), "kubriko-creator")?.toString()?.contains(newToken) == true
        }
    }

    @Test
    fun anAppsBrokenFileIsReportedAndLeftAlone() = runTest {
        installApp(AiConfigFileClient.CURSOR, "{ broken")
        val controller = controller()
        controller.connectConfigFile(AiConfigFileClient.CURSOR)
        val failed = withContext(Dispatchers.IO) { withTimeout(5_000) { controller.statuses.first { it[AiConfigFileClient.CURSOR.id] is AiClientStatus.Failed } } }
        assertTrue((failed[AiConfigFileClient.CURSOR.id] as AiClientStatus.Failed).output.isNotBlank())
        assertEquals("{ broken", configFileOf(AiConfigFileClient.CURSOR).readText())
        assertEquals(emptySet(), mcp!!.settings.value.connectedClients)
    }

    @Test
    fun anAppThatIsntInstalledIsntConnected() = runTest {
        val controller = controller()
        controller.connectConfigFile(AiConfigFileClient.CURSOR)
        controller.awaitStatus(AiConfigFileClient.CURSOR, AiClientStatus.NotInstalled)
        assertFalse(configFileOf(AiConfigFileClient.CURSOR).exists())
        assertFalse(mcp!!.settings.value.isEnabled)
    }

    @Test
    fun connectingWhileAiFeaturesAreOffDoesntWaitForTheServerForever() = runTest {
        installApp(AiConfigFileClient.CURSOR)
        val controller = controller(isAiEnabled = MutableStateFlow(false))
        controller.connectConfigFile(AiConfigFileClient.CURSOR)
        controller.awaitStatus(AiConfigFileClient.CURSOR, AiClientStatus.Connected)
        assertEquals(McpServerState.Off, mcp!!.state.value)
        controller.refresh()
        controller.awaitStatus(AiClient.CLAUDE_CODE, AiClientStatus.NotConnected)
    }
}
