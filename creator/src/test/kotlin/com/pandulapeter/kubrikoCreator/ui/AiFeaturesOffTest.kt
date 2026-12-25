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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.commands.AiStep
import com.pandulapeter.kubrikoCreator.commands.AiStepOrigin
import com.pandulapeter.kubrikoCreator.commands.CommandHistory
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.PlayTargets
import com.pandulapeter.kubrikoCreator.commands.RunApprovals
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.git.GitState
import com.pandulapeter.kubrikoCreator.settings.CreatorSettings
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.actorTypes.EditedType
import com.pandulapeter.kubrikoCreator.ui.actorTypes.LocalPageViewSetting
import com.pandulapeter.kubrikoCreator.ui.actorTypes.PageViewSetting
import com.pandulapeter.kubrikoCreator.ui.assistant.LocalWritersRoom
import com.pandulapeter.kubrikoCreator.ui.assistant.RunApprovalCard
import com.pandulapeter.kubrikoCreator.ui.assistant.ScreenplayOfferCard
import com.pandulapeter.kubrikoCreator.ui.assistant.StarterPrompts
import com.pandulapeter.kubrikoCreator.ui.components.DescriptionPreview
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.gameMap.GameMapView
import com.pandulapeter.kubrikoCreator.ui.git.ScreenplayReminder
import com.pandulapeter.kubrikoCreator.ui.mcp.AiActivityBar
import com.pandulapeter.kubrikoCreator.ui.scenes.SceneOutdatedNote
import com.pandulapeter.kubrikoCreator.ui.screenplay.PageEditor
import com.pandulapeter.kubrikoCreator.ui.settings.CreatorSettingsDialog
import com.pandulapeter.kubrikoCreator.ui.settings.CreatorSettingsPage
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import com.pandulapeter.kubrikoCreator.workspace.SessionState
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * With AI features off (Creator settings), the parts of the app that show AI show none of it.
 */
@OptIn(ExperimentalTestApi::class)
class AiFeaturesOffTest {

    @Composable
    private fun WorkspaceParts() = Column {
        WorkspaceToolbar(
            sessionState = SessionState.Idle,
            isBuilding = false,
            history = MutableStateFlow(CommandHistory()),
            onUndo = {},
            onRedo = {},
            gitState = MutableStateFlow(GitState.NoRepository),
            isAiConnected = true,
            assistantAttention = AssistantAttention.NEEDS_ANSWER,
            openPanel = SidePanel.AI,
            onPanelToggled = {},
            playTargets = PlayTargets(listOf(PlayTarget.DESKTOP), PlayTarget.DESKTOP),
            onPlayTargetsOpened = {},
            onPlayTargetChosen = {},
            entryPoints = null,
            onEntryPointChosen = {},
            runningTools = emptyList(),
            onRunTool = {},
            onStopTool = {},
            onPlay = {},
            onStop = {},
            onOpenProjectSettings = {},
            onOpenTargets = {},
            onSetUpMoreDevices = {},
            statesSetting = StatesSetting(),
            onOpenSettings = {},
        )
        AiActivityBar(
            steps = listOf(AiStep(id = 0, toolName = "edit_block", target = null, isRunning = true, clientName = "Claude Code")),
            isFollowing = true,
            onFollowingChange = {},
            onClick = {},
        )
        GameMapView(modifier = Modifier.height(80.dp), digest = null, onTypeSelected = {}, onSceneSelected = {})
        StarterPrompts(draft = TextFieldState(), onWritten = {})
        CompositionLocalProvider(LocalDescriptionWriter provides DescriptionWriter(isBusy = false) {}) {
            DescriptionPreview(name = "Ball", description = null, maximumLength = 200, onDescriptionChange = {}, action = { WriteDescriptionButton(prompt = "") })
        }
        WelcomeScreen(error = null, errorArguments = emptyList(), recentProjects = emptyList(), onNewProject = {}, onOpenProject = {}, onForgetRecentProject = {}, onOpenSettings = {})
        WorkspaceHint(Modifier.height(240.dp))
        SceneOutdatedNote(isWaitingForApproval = true, onReload = {})
        RunApprovalCard(request = RunApprovals.RunRequest(id = 1, origin = AiStepOrigin("conversation"), changedCount = 2), onAnswer = {})
        CompositionLocalProvider(LocalDescriptionWriter provides DescriptionWriter(isBusy = false) {}) {
            ScreenplayReminder()
            ScreenplayOfferCard(isShown = true, onAnswered = {})
        }
    }

    private fun ComposeUiTest.shownTexts() = onAllNodes(SemanticsMatcher("any node") { true }, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .flatMap { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                node.config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()
        }

    @Test
    fun theWorkspaceShowsNoAiWithAiFeaturesOff() = uiTest(width = 1280, height = 900) {
        showing { CompositionLocalProvider(LocalIsAiEnabled provides false) { WorkspaceParts() } }
        val aiTexts = shownTexts().filter { AI_WORDS.containsMatchIn(it) }
        assertEquals(emptyList(), aiTexts)
        onNodeWithText("Settings").assertExists()
        onNodeWithText("The whole game at a glance", substring = true).assertExists()
        onNodeWithText("What should I do next?").assertDoesNotExist()
        saveSnapshot("ai-off-workspace")
    }

    @Test
    fun theMenusHaveNoAiPanelWithAiFeaturesOff() = listOf(true, false).forEach { hasSystemMenuBar ->
        assertTrue(appMenus(isAiEnabled = false, hasSystemMenuBar = hasSystemMenuBar).none { AppAction.TOGGLE_AI in it.actions })
    }

    @Test
    fun theSamePartsShowTheAiWithAiFeaturesOn() = uiTest(width = 1280, height = 900) {
        showing { WorkspaceParts() }
        assertTrue(shownTexts().any { AI_WORDS.containsMatchIn(it) })
        onNodeWithText("AI").assertExists()
        onNodeWithText("What should I do next?").assertExists()
    }

    @Test
    fun aProblemsMenuInTheConsoleAsksTheAssistantOnlyWithAiFeaturesOn() = listOf(true, false).forEach { isAiEnabled ->
        uiTest {
            val problem = ConsoleEntry.Problem("Unresolved reference", location = null)
            showing {
                CompositionLocalProvider(LocalIsAiEnabled provides isAiEnabled) {
                    Console(
                        lines = ConsoleLines(1, listOf(problem), latestProblem = problem, problemCount = 1, firstProblem = problem, firstProblemNumber = 0),
                        isExpanded = true,
                        onExpandedChange = {},
                        onClear = {},
                        listHeight = 200.dp,
                        problemActions = ConsoleProblemActions(onOpen = {}, onAskToFix = {}),
                    )
                }
            }
            assertEquals(isAiEnabled, shownTexts().any { AI_WORDS.containsMatchIn(it) }, "the line's own link and the summary above it")
            onNodeWithText("Unresolved reference").performMouseInput { rightClick() }
            onNodeWithText("Copy line").assertExists()
            assertEquals(isAiEnabled, shownTexts().any { AI_WORDS.containsMatchIn(it) })
        }
    }

    @Test
    fun theSettingsTurnAiFeaturesOffAndChooseTheThemeSizeAndHowTheAiShows() = uiTest(width = 960, height = 640) {
        val changes = mutableListOf<Any?>()
        showing {
            CreatorSettingsDialog(
                settings = CreatorSettings(),
                homeFolder = File("/Users/me"),
                onAiEnabledChange = { changes += it },
                onThemeChange = { changes += it },
                onInterfaceScaleChange = { changes += it },
                onDefaultProjectFolderChange = { changes += it },
                onFollowingAiChange = { changes += "follow $it" },
                onAiFollowDelayChange = { changes += it },
                onTurnReviewShownChange = { changes += "review $it" },
                onConversationProjectsKeptChange = { changes += "keep $it" },
                onSceneGridSizeChange = {},
                onSnappingToGridChange = {},
                onDismiss = {},
            )
        }
        onNodeWithText("Dark").performClick()
        onNodeWithText("118%").performClick()
        saveSnapshot("creator-settings")
        onNodeWithText("Editor").performClick()
        onNodeWithText(File("/Users/me").path).assertExists()
        onNodeWithText("Use the home folder").assertDoesNotExist()
        onNodeWithText("AI").performClick()
        onNodeWithText("Follow the AI").performClick()
        onNodeWithText("1 s").performClick()
        onNodeWithText("Keep and Undo after each answer").performClick()
        onNodeWithText("100").performScrollTo().performClick()
        saveSnapshot("creator-settings-ai-scrolled")
        onNodeWithText("AI features").performScrollTo().performClick()
        assertEquals(listOf<Any?>(ThemeChoice.DARK, 1f, "follow false", 1_000, "review true", "keep 100", false), changes)
        saveSnapshot("creator-settings-ai")
    }

    @Test
    fun withAiFeaturesOffTheOtherSettingsOfTheAiPageCantBeChanged() = uiTest(width = 960, height = 640) {
        showing {
            CreatorSettingsDialog(
                settings = CreatorSettings(isAiEnabled = false),
                homeFolder = File("/Users/me"),
                onAiEnabledChange = {},
                onThemeChange = {},
                onInterfaceScaleChange = {},
                onDefaultProjectFolderChange = {},
                onFollowingAiChange = {},
                onAiFollowDelayChange = {},
                onTurnReviewShownChange = {},
                onConversationProjectsKeptChange = {},
                onSceneGridSizeChange = {},
                onSnappingToGridChange = {},
                onDismiss = {},
                initialPage = CreatorSettingsPage.AI,
            )
        }
        listOf("Follow the AI", "1 s", "Keep and Undo after each answer", "50", "100").forEach { onNodeWithText(it).assertIsNotEnabled() }
        onNodeWithText("50").performScrollTo()
        saveSnapshot("creator-settings-ai-off")
    }

    @Test
    fun aFindingsMenuAsksTheAssistantOnlyWithAiFeaturesOn() = listOf(true, false).forEach { isAiEnabled ->
        uiTest {
            showing {
                CompositionLocalProvider(LocalIsAiEnabled provides isAiEnabled, LocalDescriptionWriter provides DescriptionWriter(isBusy = false) {}) {
                    HealthFindingRow(finding = HealthFinding(HealthFinding.Kind.UNUSED_ACTOR_TYPE, RelationSubject.Type("Ball")), onOpen = null)
                }
            }
            onNodeWithText("No Scene places it, and no Block adds it.").performMouseInput { rightClick() }
            onNodeWithText("Copy").assertExists()
            assertEquals(isAiEnabled, shownTexts().any { AI_WORDS.containsMatchIn(it) })
        }
    }

    @Test
    fun aPageIsTurnedIntoAStoryOnlyWithAiFeaturesOn() = listOf(true, false).forEach { isAiEnabled ->
        uiTest(width = 900, height = 320) {
            showing {
                CompositionLocalProvider(LocalIsAiEnabled provides isAiEnabled, LocalWritersRoom provides {}) {
                    PageEditor(name = "hero", text = "# The hero\n", onSave = { _, onResult -> onResult(true) })
                }
            }
            assertEquals(isAiEnabled, shownTexts().any { AI_WORDS.containsMatchIn(it) })
        }
    }

    @Test
    fun aLineWrittenOnAPageGoesToTheAssistantOnlyWithAiFeaturesOn() = listOf(true, false).forEach { isAiEnabled ->
        uiTest(width = 1400, height = 900) {
            val edited = EditedType(ActorTypeDefinition("Ball", description = "Bounces.", events = listOf(EventDefinition(EventType.EVERY_FRAME))))
            showing {
                CompositionLocalProvider(
                    LocalIsAiEnabled provides isAiEnabled,
                    LocalDescriptionWriter provides DescriptionWriter(isBusy = false) {},
                    LocalPageViewSetting provides PageViewSetting(isPage = true, onChange = {}),
                ) { edited.Editor() }
            }
            onNodeWithText("Write a line…").performClick()
            waitForIdle()
            onNode(hasSetTextAction() and isFocused()).performTextInput("Greet the player")
            onNodeWithText("Keep it as a note of what is still to be made").assertExists()
            assertEquals(isAiEnabled, shownTexts().any { "ask the assistant" in it })
        }
    }

    private companion object {
        val AI_WORDS = Regex("""\b(AI|Claude|assistant|agent|MCP)\b""", RegexOption.IGNORE_CASE)
    }
}
