/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import com.pandulapeter.kubrikoCreator.ai.assistant.AcpAgent
import com.pandulapeter.kubrikoCreator.ai.assistant.Assistant
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantController
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantSettingsStore
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantStorage
import com.pandulapeter.kubrikoCreator.ai.assistant.FakeAgentLauncher
import com.pandulapeter.kubrikoCreator.ai.assistant.SecretStore
import com.pandulapeter.kubrikoCreator.mcp.McpController
import com.pandulapeter.kubrikoCreator.mcp.McpSettingsStore
import com.pandulapeter.kubrikoCreator.mcp.McpToolServer
import com.pandulapeter.kubrikoCreator.mcp.clients.AiClientsController
import com.pandulapeter.kubrikoCreator.mcp.clients.ProcessRunner
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.io.File

/**
 * Shows the whole workspace screen on the project of the controller [createController] makes in the given scope, with no
 * AI tool behind it, runs [block] with that controller and what the screen keeps, then closes everything.
 *
 * @param directory Where the AI's settings are kept.
 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.showingWorkspace(
    directory: File,
    createController: (CoroutineScope) -> WorkspaceController,
    isAiEnabled: () -> Boolean = { true },
    onCloseProject: () -> Unit = {},
    theme: ThemeChoice = ThemeChoice.SYSTEM,
    block: ComposeUiTest.(ShownWorkspace) -> Unit,
) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val controller = createController(scope)
    val uiState = WorkspaceUiState()
    val mcp = McpController(
        server = McpToolServer(executor = { null }, callDispatcher = Dispatchers.Default, version = "1.0.0"),
        store = McpSettingsStore(File(directory, "mcp.json")),
        scope = scope,
        ioDispatcher = Dispatchers.IO,
    )
    val assistant = AssistantController(
        scope = scope,
        runner = NoProcesses,
        storage = AssistantStorage(settings = AssistantSettingsStore(File(directory, "assistant.json")), secrets = NoSecrets),
        signInLauncher = FakeAgentLauncher(),
        ioDispatcher = Dispatchers.IO,
        createAssistant = { command, _, profile ->
            Assistant(
                agent = AcpAgent(command, FakeAgentLauncher(), AcpAgent.clientInfo("1.0.0"), scope, Dispatchers.IO),
                toolServer = McpToolServer(executor = { null }, callDispatcher = Dispatchers.Default, version = "1.0.0"),
                ioDispatcher = Dispatchers.IO,
                profile = profile,
            )
        },
    )
    try {
        showing(theme) {
            CompositionLocalProvider(LocalIsAiEnabled provides isAiEnabled()) {
            WorkspaceScreen(
                controller = controller,
                uiState = uiState,
                mcp = mcp,
                aiClients = AiClientsController(mcp = mcp, runner = NoProcesses, scope = scope, ioDispatcher = Dispatchers.IO),
                assistant = assistant,
                panelLayout = PanelLayout(emptyMap(), { _, _ -> }, {}),
                onOpenProject = {},
                onCloseProject = onCloseProject,
                onOpenSettings = {},
            )
            }
        }
        block(ShownWorkspace(controller, uiState))
    } finally {
        assistant.close()
        mcp.close()
        controller.close()
        scope.cancel()
    }
}

/**
 * The workspace [showingWorkspace] shows.
 */
internal class ShownWorkspace(
    val controller: WorkspaceController,
    val uiState: WorkspaceUiState,
)

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.awaitText(text: String, substring: Boolean = false) =
    waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }

private object NoProcesses : ProcessRunner {
    override fun exists(command: String) = false
    override fun locate(command: String): String? = null
    override fun run(command: String, arguments: List<String>) = ProcessRunner.Result(127, "")
    override fun aliases() = emptyMap<String, String>()
}

private object NoSecrets : SecretStore {
    override val isAvailable = false
    override fun read(name: String): String? = null
    override fun write(name: String, value: String) = false
    override fun delete(name: String) = Unit
}
