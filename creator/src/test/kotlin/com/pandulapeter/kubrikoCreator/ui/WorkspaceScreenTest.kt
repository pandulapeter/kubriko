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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.ai.assistant.AcpAgent
import com.pandulapeter.kubrikoCreator.ai.assistant.Assistant
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantController
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantSettingsStore
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantStorage
import com.pandulapeter.kubrikoCreator.ai.assistant.FakeAgentLauncher
import com.pandulapeter.kubrikoCreator.ai.assistant.SecretStore
import com.pandulapeter.kubrikoCreator.context.BreakoutFixture
import com.pandulapeter.kubrikoCreator.mcp.McpController
import com.pandulapeter.kubrikoCreator.mcp.McpSettingsStore
import com.pandulapeter.kubrikoCreator.mcp.McpToolServer
import com.pandulapeter.kubrikoCreator.mcp.clients.AiClientsController
import com.pandulapeter.kubrikoCreator.mcp.clients.ProcessRunner
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The whole workspace screen on the Breakout fixture, with no Gradle, git, or AI tool behind it, at the sizes a window can
 * have: everything side by side in a roomy one, and folded into tabs rather than crushed in the smallest.
 */
@OptIn(ExperimentalTestApi::class)
class WorkspaceScreenTest {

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

    /**
     * Tells the workspace shown whether its folder is there, as its watcher would.
     */
    private var onRootPresence: (Boolean) -> Unit = {}
    private var closings = 0
    private var isAiEnabled by mutableStateOf(true)
    private val repository = FakeBlockTypeRepository(BreakoutFixture.types)

    private fun showingTheBall(width: Int, height: Int, isAiPanelOpen: Boolean = true, block: ComposeUiTest.() -> Unit) = uiTest(width, height) {
        val directory = testDirectory()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        val controller = workspaceController(
            project = CreatorProject(rootDirectory = directory, name = "Breakout"),
            parentScope = scope,
            ioDispatcher = Dispatchers.IO,
            blockTypeRepository = repository,
            openGitRepository = { null },
            startWatching = { _, presence ->
                onRootPresence = presence
                AutoCloseable {}
            },
        )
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
            showing {
                CompositionLocalProvider(LocalIsAiEnabled provides isAiEnabled) {
                WorkspaceScreen(
                    controller = controller,
                    uiState = remember(controller) { WorkspaceUiState() },
                    mcp = mcp,
                    aiClients = AiClientsController(mcp = mcp, runner = NoProcesses, scope = scope, ioDispatcher = Dispatchers.IO),
                    assistant = assistant,
                    panelLayout = PanelLayout(emptyMap(), { _, _ -> }, {}),
                    onOpenProject = {},
                    onCloseProject = { closings++ },
                    onOpenSettings = {},
                )
                }
            }
            awaitText("Ball")
            onNodeWithText("Ball").performClick()
            awaitText("When added to the Scene")
            if (isAiPanelOpen) {
                onNodeWithText("AI").performClick()
                awaitSetupChip()
            }
            block()
        } finally {
            assistant.close()
            mcp.close()
            controller.close()
            scope.cancel()
        }
    }

    private fun ComposeUiTest.awaitSetupChip() =
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithContentDescription("Assistant setup").fetchSemanticsNodes().isNotEmpty() }

    private fun ComposeUiTest.awaitText(text: String, substring: Boolean = false) =
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }

    private fun tab(title: String) = hasText(title) and isSelectable()

    @Test
    fun aRoomyWindowShowsEveryColumnSideBySideAndTheAiPanelOpensOnTheAssistant() = showingTheBall(1600, 1000) {
        onNodeWithText("Appearance").assertExists()
        onNode(tab("Details")).assertDoesNotExist()
        onNodeWithText("Your own AI tool").assertDoesNotExist()
        saveSnapshot("workspace-wide")
    }

    @Test
    fun renamingTheShownTypeKeepsTheEventShown() = showingTheBall(1600, 1000, isAiPanelOpen = false) {
        onNodeWithText("End of If").assertDoesNotExist()
        onNodeWithText("Every frame").performClick()
        awaitText("End of If")
        onNode(hasText("Ball") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)).performClick()
        waitForIdle()
        onNode(hasSetTextAction() and hasText("Ball")).performTextReplacement("Puck")
        onNode(hasSetTextAction() and hasText("Puck")).performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Ball").fetchSemanticsNodes().isEmpty() }
        waitForIdle()
        onNodeWithText("End of If").assertExists()
    }

    @Test
    fun turningAiFeaturesOffTakesTheOpenPanelWithItsHeaderAway() = showingTheBall(1600, 1000) {
        runOnIdle { isAiEnabled = false }
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithContentDescription("Assistant setup").fetchSemanticsNodes().isEmpty() }
        onNodeWithContentDescription("More AI options").assertDoesNotExist()
    }

    @Test
    fun theGameMapOpensInTheCenterFromTheSidebarWithAiFeaturesOffTooAndLeadsToWhatItLists() = showingTheBall(1600, 1000, isAiPanelOpen = false) {
        runOnIdle { isAiEnabled = false }
        onNodeWithText("Game map").assertIsNotSelected().performClick()
        awaitText("The whole game at a glance", substring = true)
        awaitText("what the player moves along the bottom")
        onNodeWithText("When added to the Scene").assertDoesNotExist()
        onNode(hasText("Game map") and isSelected()).assertExists()
        saveSnapshot("workspace-game-map")
        onNodeWithText("the ball the player keeps in play with the paddle").performClick()
        awaitText("When added to the Scene")
        onNodeWithText("The whole game at a glance", substring = true).assertDoesNotExist()
    }

    @Test
    fun comingBackToTheGameMapFindsItScrolledWhereItWasLeft() = showingTheBall(1000, 300, isAiPanelOpen = false) {
        onNodeWithText("Game map").performClick()
        awaitText("Worth a look")
        onNode(hasScrollToNodeAction() and hasAnyDescendant(hasText("Worth a look"))).performScrollToIndex(11)
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Worth a look").fetchSemanticsNodes().isEmpty() }
        onNodeWithText("Custom Events").performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("what the player moves along the bottom").fetchSemanticsNodes().isEmpty() }
        onNodeWithText("Game map").performClick()
        awaitText("what the player moves along the bottom")
        onNodeWithText("Worth a look").assertDoesNotExist()
    }

    @Test
    fun theAiPanelsMenuOpensTheGameMapInTheCenterAndKeepsTheConversation() = showingTheBall(1600, 1000) {
        onNodeWithContentDescription("More AI options").performClick()
        onNodeWithText("What every conversation starts from, opened in the center").performClick()
        awaitText("The whole game at a glance", substring = true)
        onNode(hasText("Game map") and isSelected()).assertExists()
        onNodeWithContentDescription("Assistant setup").assertExists()
    }

    @Test
    fun theSmallestWindowFoldsTheDetailsIntoATabBesideTheEvents() = showingTheBall(960, 600, isAiPanelOpen = false) {
        onNodeWithText("Appearance").assertDoesNotExist()
        onNode(tab("Blocks")).assertDoesNotExist()
        saveSnapshot("workspace-narrow")
        onNode(tab("Details")).performClick()
        awaitText("Appearance")
    }

    @Test
    fun withASidePanelOpenTheSmallestWindowFoldsThePaletteTooSoTheBlocksKeepTheirRoom() = showingTheBall(960, 600) {
        onNode(tab("Blocks")).performClick()
        awaitText("Movement")
        saveSnapshot("workspace-narrowest")
    }

    @Test
    fun findingUsagesFromTheSidebarListsWhatRefersToATypeAndGoesThere() = showingTheBall(1600, 1000, isAiPanelOpen = false) {
        onAllNodesWithText("Brick").onFirst().performMouseInput { rightClick() }
        onNodeWithText("Find usages").performClick()
        awaitText("Usages of Brick")
        awaitText("Based on Brick")
        onNodeWithText("Collides with Brick").assertExists()
        saveSnapshot("workspace-usages")
        onNodeWithText("Based on Brick").performClick()
        awaitText("a brick worth more")
    }

    @Test
    fun searchingTheTextsFindsAScreenTextAndGoesToItsManagerType() = showingTheBall(1600, 1000, isAiPanelOpen = false) {
        onNodeWithText("Search").performClick()
        awaitText("Type to find text in the project", substring = true)
        onNode(hasSetTextAction() and hasText("Find in Blocks, texts, Kotlin, and pages")).performTextInput("lives:")
        awaitText("Lives: {lives}")
        onNodeWithText("Lives: {lives}").performClick()
        awaitText("the score and the lives")
    }

    @Test
    fun theFolderGoneNoticeOffersLocateAndClose() = showingTheBall(1600, 1000, isAiPanelOpen = false) {
        val notice = "The folder of this project is gone"
        runOnIdle { onRootPresence(false) }
        awaitText(notice, substring = true)
        onNodeWithText("Locate…").assertExists()
        saveSnapshot("workspace-folder-gone")
        onNodeWithText("Close project").performClick()
        runOnIdle { assertEquals(1, closings) }
        runOnIdle { onRootPresence(true) }
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(notice, substring = true).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun aGeneratedFileChangedByHandIsNamedInANoticeThatDiscardsItsEditsOnceConfirmed() {
        repository.supportFilesChangedByHand = setOf("GeneratedScenes")
        showingTheBall(1600, 1000, isAiPanelOpen = false) {
            val notice = "GeneratedScenes.kt was changed outside Kubriko Creator"
            awaitText(notice, substring = true)
            saveSnapshot("workspace-generated-file-changed")
            onNodeWithText("Discard the edits").performClick()
            awaitText("Discard the edits to GeneratedScenes.kt?")
            onNodeWithText("Discard").performClick()
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(notice, substring = true).fetchSemanticsNodes().isEmpty() }
            assertEquals("regenerate overwriting GeneratedScenes", repository.writes.last())
        }
    }

    @Test
    fun theNoticeOfGeneratedFilesChangedByHandCanBeDismissed() {
        repository.supportFilesChangedByHand = setOf("GeneratedScenes")
        showingTheBall(1600, 1000, isAiPanelOpen = false) {
            val notice = "GeneratedScenes.kt was changed outside Kubriko Creator"
            awaitText(notice, substring = true)
            onNodeWithText("Not now").performClick()
            waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(notice, substring = true).fetchSemanticsNodes().isEmpty() }
        }
    }

    private fun velocityOfTheBall(): Pair<Float, Float> {
        val ball = repository.stored.getValue("Ball") as ActorTypeDefinition
        val velocity = ball.events.first().blocks.single() as BlockDefinition.SetVelocity
        return (velocity.x as NumberValue.Fixed).value to (velocity.y as NumberValue.Fixed).value
    }

    @Test
    fun undoInAValueFieldStepsTheProjectWhileAFilterKeepsItsOwn() = showingTheBall(1600, 1000, isAiPanelOpen = false) {
        fun field(text: String) = onNode(hasSetTextAction() and hasText(text))
        fun undoIn(text: String) {
            field(text).performKeyInput { withKeyDown(shortcutKey) { pressKey(Key.Z) } }
            waitForIdle()
        }
        field("200").performTextInput("5")
        waitUntil(timeoutMillis = 5_000) { velocityOfTheBall() == 2005f to -300f }
        field("-300").performTextInput("7")
        waitUntil(timeoutMillis = 5_000) { velocityOfTheBall() == 2005f to -3007f }

        field("Filter types, Scenes, and files").performTextInput("Brick")
        waitForIdle()
        undoIn("Brick")
        onNode(hasSetTextAction() and hasText("Brick")).assertDoesNotExist()
        assertEquals(2005f to -3007f, velocityOfTheBall())

        field("-3007").requestFocus()
        undoIn("-3007")
        waitUntil(timeoutMillis = 5_000) { velocityOfTheBall() == 2005f to -300f }
        field("-300").assertExists()
        field("2005").assertExists()
        onNode(hasContentDescription("Redo", substring = true)).assertIsEnabled()
    }
}
