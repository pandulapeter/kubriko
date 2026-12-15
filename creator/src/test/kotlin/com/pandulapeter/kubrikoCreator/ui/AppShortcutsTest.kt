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

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.test.withKeysDown
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubrikoCreator.commands.CommandHistory
import com.pandulapeter.kubrikoCreator.commands.HistoryEntry
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.screenplay.DeletePage
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.CreatorDialog
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.components.LocalOpenDialogs
import com.pandulapeter.kubrikoCreator.workspace.SessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class AppShortcutsTest {

    private fun actionOf(key: Key, isShift: Boolean = false, isAlt: Boolean = false) = appActionOf(key, isShortcutPressed = true, isShiftPressed = isShift, isAltPressed = isAlt)

    @Test
    fun everyShortcutAsksForItsOwnAction() {
        assertEquals(AppAction.PLAY, actionOf(Key.R))
        assertEquals(AppAction.STOP, actionOf(Key.R, isShift = true))
        assertEquals(AppAction.SETTINGS, actionOf(Key.Comma))
        assertEquals(AppAction.CLOSE_PROJECT, actionOf(Key.W))
        assertEquals(AppAction.UNDO, actionOf(Key.Z))
        assertEquals(AppAction.REDO, actionOf(Key.Z, isShift = true))
        assertEquals(AppAction.FILTER_SIDEBAR, actionOf(Key.F))
        assertEquals(AppAction.FIND_IN_PROJECT, actionOf(Key.F, isShift = true))
        assertEquals(AppAction.QUICK_OPEN, actionOf(Key.P))
    }

    @Test
    fun noTwoActionsShareAShortcutAndNoneTakesRedosOtherKey() {
        val shortcuts = AppAction.entries.mapNotNull { it.shortcut?.label(isMacOs = false) }
        assertEquals(shortcuts.distinct(), shortcuts)
        assertNull(actionOf(Key.Y))
    }

    @Test
    fun aKeyWithoutCmdOrCtrlOrWithAltIsNoShortcut() {
        assertNull(appActionOf(Key.R, isShortcutPressed = false, isShiftPressed = false, isAltPressed = false))
        assertNull(actionOf(Key.F, isAlt = true))
    }

    @Test
    fun aShortcutIsWrittenAsTheSystemWritesIts() {
        assertEquals("⌘R", AppAction.PLAY.shortcut?.label(isMacOs = true))
        assertEquals("⇧⌘R", AppAction.STOP.shortcut?.label(isMacOs = true))
        assertEquals("Ctrl+R", AppAction.PLAY.shortcut?.label(isMacOs = false))
        assertEquals("Ctrl+Shift+R", AppAction.STOP.shortcut?.label(isMacOs = false))
        assertEquals("Ctrl+,", AppAction.SETTINGS.shortcut?.label(isMacOs = false))
    }

    @Test
    fun theMenuBarTakesNoShortcutATextFieldNeeds() = assertEquals(
        listOf(AppAction.CLOSE_PROJECT, AppAction.SETTINGS, AppAction.QUICK_OPEN, AppAction.PLAY, AppAction.STOP),
        AppAction.entries.filter { it.isMenuAccelerator },
    )

    /**
     * Presses Cmd/Ctrl+R and Cmd/Ctrl+Z, and Cmd/Ctrl+Shift+R, with [actions] handling the keys as the window does and undo the
     * way the workspace does, and returns what ran.
     */
    private fun ranByKeys(actions: AppActions): List<String> {
        val ran = mutableListOf<String>()
        actions.setOfWorkspace(this, mapOf(AppAction.PLAY to { ran += "play" }, AppAction.UNDO to { ran += "undo of the menu" }))
        uiTest(width = 200, height = 200) {
            showing {
                val focusRequester = remember { FocusRequester() }
                LaunchedEffect(Unit) { focusRequester.requestFocus() }
                Box(Modifier.onPreviewKeyEvent(actions::onKey).onPreviewKeyEvent { event -> (event.toHistoryStep() == true).also { if (it) ran += "undo" } }) {
                    Box(Modifier.size(50.dp).focusRequester(focusRequester).focusable().testTag("focused"))
                }
            }
            onNodeWithTag("focused").performKeyInput {
                withKeyDown(shortcutKey) {
                    pressKey(Key.R)
                    pressKey(Key.Z)
                }
                withKeysDown(listOf(shortcutKey, Key.ShiftLeft)) { pressKey(Key.R) }
                withKeyDown(otherModifierKey) { pressKey(Key.R) }
            }
            waitForIdle()
        }
        return ran
    }

    @Test
    fun withoutASystemMenuBarTheKeysRunWhatCanBeDoneOnceEach() = assertEquals(listOf("play", "undo"), ranByKeys(AppActions(hasSystemMenuBar = false)))

    @Test
    fun withASystemMenuBarItsAcceleratorsAreLeftToItAndUndoStaysWithTheWorkspace() = assertEquals(listOf("undo"), ranByKeys(AppActions(hasSystemMenuBar = true)))

    private fun ComposeUiTest.showingWorkspaceActions(
        actions: AppActions,
        uiState: WorkspaceUiState = WorkspaceUiState(),
        history: CommandHistory = CommandHistory(),
        state: () -> RegisteredState,
        ran: MutableList<String> = mutableListOf(),
    ) = showing {
        CompositionLocalProvider(LocalAppActions provides actions, LocalOpenDialogs provides actions.openDialogs, LocalIsAiEnabled provides state().isAiEnabled) {
            if (state().isShown) {
                RegisterWorkspaceActions(
                    uiState = uiState,
                    sessionState = state().session,
                    isBuilding = state().isBuilding,
                    history = remember { MutableStateFlow(history) },
                    onHistoryStep = { isUndo -> ran += if (isUndo) "undo" else "redo" },
                    onPanelToggled = { panel -> ran += panel.name },
                    onPlay = { ran += "play" },
                    onStop = { ran += "stop" },
                )
            }
            if (state().isAsking) CreatorDialog(title = "Sure?", maxWidth = 300.dp, onDismiss = {}, confirmButton = {}) {}
        }
    }

    private data class RegisteredState(
        val session: SessionState = SessionState.Idle,
        val isBuilding: Boolean = false,
        val isAiEnabled: Boolean = true,
        val isShown: Boolean = true,
        val isAsking: Boolean = false,
    )

    @Test
    fun playAndStopAreOfferedOnlyWhenTheToolbarOffersThem() = uiTest {
        var state by mutableStateOf(RegisteredState())
        val actions = AppActions()
        val ran = mutableListOf<String>()
        showingWorkspaceActions(actions, state = { state }, ran = ran)
        waitForIdle()
        assertNotNull(actions[AppAction.PLAY]).invoke()
        assertNull(actions[AppAction.STOP])
        state = RegisteredState(isBuilding = true)
        waitForIdle()
        assertNull(actions[AppAction.PLAY])
        assertNull(actions[AppAction.STOP])
        state = RegisteredState(session = SessionState.Running(SessionMode.PLAY))
        waitForIdle()
        assertNull(actions[AppAction.PLAY])
        assertNotNull(actions[AppAction.STOP]).invoke()
        assertEquals(listOf("play", "stop"), ran)
    }

    @Test
    fun undoAndRedoAreOfferedOnlyWithAStepToTakeAndTheAiPanelOnlyWithAiFeaturesOn() = uiTest {
        var state by mutableStateOf(RegisteredState())
        val actions = AppActions()
        val ran = mutableListOf<String>()
        val deletion = Invocation(DeletePage, DeletePage.Input("Story")).let { HistoryEntry(revert = it, reapply = it) }
        showingWorkspaceActions(actions, history = CommandHistory(undoable = listOf(deletion)), state = { state }, ran = ran)
        waitForIdle()
        assertNotNull(actions[AppAction.UNDO]).invoke()
        assertEquals(listOf("undo"), ran)
        assertNull(actions[AppAction.REDO])
        assertNotNull(actions[AppAction.TOGGLE_AI])
        state = RegisteredState(isAiEnabled = false)
        waitForIdle()
        assertNull(actions[AppAction.TOGGLE_AI])
        assertNotNull(actions[AppAction.TOGGLE_SEARCH])
    }

    @Test
    fun nothingCanBeDonePastAnOpenDialogNorInAWorkspaceThatLeft() = uiTest {
        var state by mutableStateOf(RegisteredState())
        val actions = AppActions()
        actions.ofWindow = mapOf(AppAction.SETTINGS to {})
        showingWorkspaceActions(actions, state = { state })
        waitForIdle()
        assertNotNull(actions[AppAction.PLAY])
        state = RegisteredState(isAsking = true)
        waitForIdle()
        assertNull(actions[AppAction.PLAY])
        assertNull(actions[AppAction.SETTINGS])
        state = RegisteredState(isShown = false)
        waitForIdle()
        assertNull(actions[AppAction.PLAY])
        assertNotNull(actions[AppAction.SETTINGS])
    }

    @Test
    fun aWorkspaceLeavingLateKeepsTheActionsOfTheOneThatTookItsPlace() {
        val actions = AppActions()
        actions.setOfWorkspace("first", mapOf(AppAction.PLAY to {}))
        actions.setOfWorkspace("second", mapOf(AppAction.STOP to {}))
        actions.clearWorkspace("first")
        assertNull(actions[AppAction.PLAY])
        assertNotNull(actions[AppAction.STOP])
        actions.reset()
        assertNull(actions[AppAction.STOP])
    }
}
