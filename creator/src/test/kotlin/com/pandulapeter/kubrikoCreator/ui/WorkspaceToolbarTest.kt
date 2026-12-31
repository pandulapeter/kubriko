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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.requestFocus
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubrikoCreator.commands.CommandHistory
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.PlayTargets
import com.pandulapeter.kubrikoCreator.git.GitState
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.theme.DEFAULT_INTERFACE_SCALE
import com.pandulapeter.kubrikoCreator.workspace.EntryPoints
import com.pandulapeter.kubrikoCreator.workspace.SessionState
import com.pandulapeter.kubrikoCreator.workspace.StartPhase
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceStatus
import com.pandulapeter.kubrikoCreator.workspace.desktopEntryPoints
import com.pandulapeter.kubrikoCreator.workspace.entryPointsOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class WorkspaceToolbarTest {

    @Test
    fun theButtonsAtTheEndStayInPlaceWhileTheGameRuns() = uiTest(width = 1200, height = 80) {
        var sessionState by mutableStateOf<SessionState>(SessionState.Idle)
        showing { Toolbar(sessionState) }
        val idle = onNodeWithContentDescription("Settings").fetchSemanticsNode().boundsInRoot
        sessionState = SessionState.Running(SessionMode.PLAY)
        waitForIdle()
        saveSnapshot("workspace-toolbar-playing")
        assertEquals(idle, onNodeWithContentDescription("Settings").fetchSemanticsNode().boundsInRoot)
    }

    @Test
    fun theGameModuleIsOfferedOnlyWhileThereIsAChoiceAndNothingRuns() = uiTest(width = 1200, height = 80) {
        var sessionState by mutableStateOf<SessionState>(SessionState.Idle)
        var entryPoints by mutableStateOf<EntryPoints?>(null)
        showing { Toolbar(sessionState, entryPoints) }
        entryPoints = entryPointsOf(desktopEntryPoints(":"))
        waitForIdle()
        onNodeWithText("Root module").assertDoesNotExist()
        entryPoints = entryPointsOf(desktopEntryPoints(":app:desktop") + desktopEntryPoints(":app:demo"))
        waitForIdle()
        val play = onNode(hasText("Play") and hasClickAction()).fetchSemanticsNode().boundsInRoot
        val module = onNodeWithText("app:desktop").fetchSemanticsNode().boundsInRoot
        val target = onNodeWithText("Desktop").fetchSemanticsNode().boundsInRoot
        assertTrue(play.right <= module.left && module.right <= target.left, "Play, then the module, then the target: $play, $module, $target")
        saveSnapshot("workspace-toolbar-game-module")
        sessionState = SessionState.Running(SessionMode.PLAY)
        waitForIdle()
        onNodeWithText("app:desktop").assertDoesNotExist()
    }

    @Test
    fun playWaitsForTheBuildThatRuns() = uiTest(width = 1200, height = 80) {
        var isBuilding by mutableStateOf(true)
        var plays = 0
        showing { Toolbar(SessionState.Idle, isBuilding = isBuilding, onPlay = { plays++ }) }
        onNode(hasText("Play") and hasClickAction()).assertIsNotEnabled()
        saveSnapshot("workspace-toolbar-building")
        isBuilding = false
        waitForIdle()
        onNode(hasText("Play") and hasClickAction()).assertIsEnabled().performClick()
        assertEquals(1, plays)
    }

    @Test
    fun aStartingGameSaysWhatItWaitsForAndForHowLong() = uiTest(width = 1200, height = 80) {
        mainClock.autoAdvance = false
        val emulator = PlayTarget(id = "android-emulator:Medium_Phone", kind = PlayTarget.Kind.ANDROID, name = "Medium Phone")
        var sessionState by mutableStateOf<SessionState>(SessionState.Starting(SessionMode.PLAY, emulator, isFirstBuild = true))
        showing { Toolbar(sessionState) }
        mainClock.advanceTimeByFrame()
        onNodeWithText("Building for the first time, which takes a few minutes…").assertExists()
        onNodeWithText("·", substring = true).assertDoesNotExist()
        mainClock.advanceTimeBy(42_100)
        onNodeWithText("· 42 s").assertIsDisplayed()
        saveSnapshot("workspace-toolbar-first-build")
        sessionState = SessionState.Starting(SessionMode.PLAY, emulator, StartPhase(WorkspaceStatus.ANDROID_EMULATOR_STARTING, listOf("Medium Phone")), isFirstBuild = true)
        mainClock.advanceTimeBy(83_000)
        onNodeWithText("Starting the emulator Medium Phone, which can take a minute…").assertIsDisplayed()
        onNodeWithText("· 2 min 5 s").assertIsDisplayed()
        saveSnapshot("workspace-toolbar-emulator")
        sessionState = SessionState.Starting(SessionMode.PLAY, emulator, number = 2)
        mainClock.advanceTimeBy(6_100)
        onNodeWithText("· 6 s").assertIsDisplayed()
        sessionState = SessionState.Running(SessionMode.PLAY, emulator)
        mainClock.advanceTimeBy(100)
        onNodeWithText("·", substring = true).assertDoesNotExist()
    }

    @Test
    fun aStartThatWaitsForTheUserIsNotTimedAndLeavesItToTheNoticeToSaySoAloud() = uiTest(width = 1200, height = 80) {
        mainClock.autoAdvance = false
        showing { Toolbar(SessionState.Starting(SessionMode.PLAY, phase = StartPhase(WorkspaceStatus.GAME_STARTING), isWaitingForUser = true)) }
        mainClock.advanceTimeBy(42_100)
        onNodeWithText("Waiting to start").assertIsDisplayed().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.LiveRegion))
        onNodeWithText("·", substring = true).assertDoesNotExist()
        saveSnapshot("workspace-toolbar-start-waiting")
    }

    @Test
    fun aNarrowToolbarCutsWhatAStartWaitsForButNeverItsTime() = uiTest(width = 760, height = 80) {
        mainClock.autoAdvance = false
        val name = "A very long name of an emulator someone made for a tablet"
        val phase = StartPhase(WorkspaceStatus.ANDROID_EMULATOR_STARTING, listOf(name))
        showing { Toolbar(SessionState.Starting(SessionMode.PLAY, PlayTarget(id = "android-emulator:Tablet", kind = PlayTarget.Kind.ANDROID, name = name), phase)) }
        mainClock.advanceTimeBy(42_100)
        saveSnapshot("workspace-toolbar-building-narrow")
        val time = onNodeWithText("· 42 s").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val text = onNodeWithText("Starting the emulator $name", substring = true).fetchSemanticsNode().boundsInRoot
        val undo = onNodeWithContentDescription("Undo").fetchSemanticsNode().boundsInRoot
        assertTrue(text.right <= time.left && time.right <= undo.left && text.height < 30f, "One line, its time after it: $text, $time, $undo")
    }

    @Test
    fun undoIsOfferedForAnEditorsOwnStepsWhenTheWorkspaceHasNone() = uiTest(width = 1200, height = 80) {
        val editor = object : EditorHistory {
            override var canUndo by mutableStateOf(false)
            override val canRedo = false

            override fun undo() = canUndo

            override fun redo() = false
        }
        var undos = 0
        showing { Toolbar(SessionState.Idle, editorHistory = editor, onUndo = { undos++ }) }
        onNodeWithContentDescription("Undo").assertIsNotEnabled()
        editor.canUndo = true
        waitForIdle()
        onNodeWithContentDescription("Undo").assertIsEnabled().performClick()
        assertEquals(1, undos)
    }

    @Test
    fun aPanelsToggleSaysWhetherItIsOpenAndKeepsTheFocus() = uiTest(width = 1200, height = 80) {
        var openPanel by mutableStateOf<SidePanel?>(null)
        showing { Toolbar(SessionState.Idle, openPanel = openPanel, onPanelToggled = { openPanel = it.takeIf { openPanel != it } }) }
        onNodeWithText("Search").assertIsOff().requestFocus()
        onNodeWithText("Search").performClick().assertIsOn().assertIsFocused()
        saveSnapshot("workspace-toolbar-panel-open")
        onNodeWithText("Search").performClick().assertIsOff().assertIsFocused()
    }

    @Test
    fun versionControlsToggleShowsTheBranchAndSaysWhatItIs() = uiTest(width = 1200, height = 80) {
        var gitState by mutableStateOf<GitState>(GitState.NoRepository)
        var toggled = 0
        showing { Toolbar(SessionState.Idle, gitState = gitState, onPanelToggled = { toggled++ }) }
        onNodeWithText("Version control").assertIsDisplayed()
        gitState = GitState.Ready(branch = "main", changes = emptyList(), history = emptyList())
        waitForIdle()
        onNodeWithText("main").assertIsDisplayed()
        onNodeWithContentDescription("Version control, on the branch main").assertIsDisplayed()
        saveSnapshot("workspace-toolbar-branch")
        onNodeWithText("main").performClick()
        assertEquals(1, toggled)
    }

    @Test
    fun aLongBranchNameIsCutShortRatherThanPushingTheButtonsOut() = uiTest(width = 900, height = 80) {
        val branch = "feature/" + "a-very-long-branch-name-".repeat(8)
        showing { Toolbar(SessionState.Idle, gitState = GitState.Ready(branch = branch, changes = emptyList(), history = emptyList())) }
        val settings = onNodeWithContentDescription("Settings").fetchSemanticsNode().boundsInRoot
        assertTrue(settings.width > 20f && settings.right <= onRoot().fetchSemanticsNode().boundsInRoot.right, "The gear stays whole, in the window: $settings")
        assertTrue(onNodeWithText(branch).fetchSemanticsNode().boundsInRoot.height < 30f, "The branch stays on one line")
        saveSnapshot("workspace-toolbar-long-branch")
    }

    @Test
    fun theAiToggleShowsADotWhileAnAnswerIsAwaited() = uiTest(width = 1200, height = 80) {
        var attention by mutableStateOf(AssistantAttention.NONE)
        showing { Toolbar(SessionState.Idle, assistantAttention = attention) }
        onNodeWithContentDescription("The assistant is waiting for your answer").assertDoesNotExist()
        attention = AssistantAttention.NEEDS_ANSWER
        waitForIdle()
        onNodeWithContentDescription("The assistant is waiting for your answer").assertIsDisplayed()
        saveSnapshot("workspace-toolbar-ai-needs-answer")
    }

    @Test
    fun theAiTogglePulsesWhileTheAssistantWorks() = uiTest(width = 1200, height = 80) {
        mainClock.autoAdvance = false
        showing { Toolbar(SessionState.Idle, assistantAttention = AssistantAttention.WORKING) }
        mainClock.advanceTimeByFrame()
        val start = aiIconInk()
        mainClock.advanceTimeBy(1_200)
        saveSnapshot("workspace-toolbar-ai-working")
        val faded = aiIconInk()
        assertTrue(faded < start * 0.8f, "The icon faded from $start to $faded.")
    }

    @Test
    fun playsTooltipNamesItsShortcut() = uiTest(width = 1200, height = 120) {
        showing { Toolbar(SessionState.Idle) }
        mainClock.autoAdvance = false
        onNode(hasText("Play") and hasClickAction()).performMouseInput { moveTo(center) }
        mainClock.advanceTimeBy(1_000)
        saveSnapshot("workspace-toolbar-play-tooltip")
        onNodeWithText(if (shortcutKey == Key.MetaLeft) "⌘R" else "Ctrl+R").assertExists()
    }

    @Test
    fun theStatesAreShownAndHiddenWhileTheGamePlaysOnTheDesktop() = uiTest(width = 1200, height = 80) {
        var sessionState by mutableStateOf<SessionState>(SessionState.Running(SessionMode.PLAY))
        var areStatesShown by mutableStateOf(false)
        showing { Toolbar(sessionState, statesSetting = StatesSetting(areStatesShown) { areStatesShown = it }) }
        onNodeWithContentDescription("Show the Actors' states").performClick()
        waitForIdle()
        assertTrue(areStatesShown)
        saveSnapshot("workspace-toolbar-states")
        onNodeWithContentDescription("Hide the Actors' states").performClick()
        waitForIdle()
        assertFalse(areStatesShown)
        sessionState = SessionState.Running(SessionMode.PLAY, PlayTarget.WEB)
        waitForIdle()
        onNodeWithContentDescription("Show the Actors' states").assertDoesNotExist()
    }

    @Test
    fun closingTheProjectIsInTheMenuAloneWhichTheToolbarHoldsWithoutASystemMenuBar() = uiTest(width = 1200, height = 80) {
        var hasSystemMenuBar by mutableStateOf(true)
        showing { CompositionLocalProvider(LocalAppActions provides AppActions(hasSystemMenuBar = hasSystemMenuBar)) { Toolbar(SessionState.Idle) } }
        onNodeWithContentDescription("Close project").assertDoesNotExist()
        onNodeWithContentDescription("Menu").assertDoesNotExist()
        hasSystemMenuBar = false
        waitForIdle()
        onNodeWithContentDescription("Menu").assertIsDisplayed()
        saveSnapshot("workspace-toolbar-menu-button")
    }

    /**
     * How much the AI toggle's icon stands out from the toolbar: the sum of its pixels' distance from the corner's color.
     */
    private fun ComposeUiTest.aiIconInk(): Float {
        val pixels = onNodeWithContentDescription("The assistant is working").captureToImage().toPixelMap()
        val background = pixels[0, 0]
        var ink = 0f
        for (x in 0 until pixels.width) {
            for (y in 0 until pixels.height) {
                val pixel = pixels[x, y]
                ink += abs(pixel.red - background.red) + abs(pixel.green - background.green) + abs(pixel.blue - background.blue)
            }
        }
        return ink
    }

    @Composable
    private fun Toolbar(
        sessionState: SessionState,
        entryPoints: EntryPoints? = null,
        isBuilding: Boolean = false,
        onPlay: () -> Unit = {},
        editorHistory: EditorHistory? = null,
        onUndo: () -> Unit = {},
        gitState: GitState = GitState.NoRepository,
        openPanel: SidePanel? = null,
        onPanelToggled: (SidePanel) -> Unit = {},
        assistantAttention: AssistantAttention = AssistantAttention.NONE,
        statesSetting: StatesSetting = StatesSetting(),
    ) = WorkspaceToolbar(
        sessionState = sessionState,
        isBuilding = isBuilding,
        history = MutableStateFlow(CommandHistory()),
        onUndo = onUndo,
        onRedo = {},
        editorHistory = editorHistory,
        gitState = MutableStateFlow(gitState),
        isAiConnected = false,
        assistantAttention = assistantAttention,
        openPanel = openPanel,
        onPanelToggled = onPanelToggled,
        playTargets = PlayTargets(listOf(PlayTarget.DESKTOP), PlayTarget.DESKTOP),
        onPlayTargetsOpened = {},
        onPlayTargetChosen = {},
        entryPoints = entryPoints,
        onEntryPointChosen = {},
        runningTools = emptyList(),
        onRunTool = {},
        onStopTool = {},
        onPlay = onPlay,
        onStop = {},
        onOpenProjectSettings = {},
        onOpenTargets = {},
        onSetUpMoreDevices = {},
        statesSetting = statesSetting,
        onOpenSettings = {},
    )

    @Test
    fun aToggleKeepsTheFocusWhenItsTooltipComesAndGoes() = uiTest(width = 1200, height = 80) {
        var attention by mutableStateOf(AssistantAttention.NONE)
        var gitState by mutableStateOf<GitState>(GitState.NoRepository)
        showing { Toolbar(SessionState.Idle, assistantAttention = attention, gitState = gitState) }
        onNodeWithText("AI").requestFocus()
        attention = AssistantAttention.NEEDS_ANSWER
        waitForIdle()
        onNodeWithText("AI").assertIsFocused()
        attention = AssistantAttention.NONE
        waitForIdle()
        onNodeWithText("AI").assertIsFocused()
        onNodeWithText("Version control").requestFocus()
        gitState = GitState.Ready(branch = "main", changes = emptyList(), history = emptyList())
        waitForIdle()
        onNodeWithText("main").assertIsFocused()
    }

    @Test
    fun aToggleWithoutRoomForItsLabelReadsItInItsTooltipHoweverItsWidthIsRounded() {
        // The interface's scale in Creator's settings on ordinary, scaled, and Retina displays.
        for (scale in listOf(0.85f, 1.15f, 1.3f, 0.85f * 1.25f, 0.85f * 1.5f, 0.85f * 2, 1.15f * 2, 1.3f * 2)) {
            val branch = GitState.Ready(branch = "a-long-name-of-a-branch", changes = emptyList(), history = emptyList())
            uiTest(width = (600 * scale / DEFAULT_INTERFACE_SCALE).toInt(), height = (120 * scale / DEFAULT_INTERFACE_SCALE).toInt()) {
                showing { Toolbar(SessionState.Idle, gitState = branch) }
                resize(OddWindow((600 * scale / DEFAULT_INTERFACE_SCALE).toInt(), (120 * scale / DEFAULT_INTERFACE_SCALE).toInt(), scale))
                waitForIdle()
                val toggle = onNode(hasText("Search") and hasClickAction())
                mainClock.autoAdvance = false
                toggle.performMouseInput { moveTo(center) }
                mainClock.advanceTimeBy(1_000)
                saveSnapshot("workspace-toolbar-search-tooltip-$scale")
                assertEquals(1, onAllNodes(hasText("Search") and !hasClickAction() and !hasAnyAncestor(hasClickAction())).fetchSemanticsNodes().size, "At $scale, ${toggle.fetchSemanticsNode().size}")
            }
        }
    }
}
