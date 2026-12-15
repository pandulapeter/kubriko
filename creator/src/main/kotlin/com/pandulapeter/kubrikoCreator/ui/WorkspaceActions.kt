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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.pandulapeter.kubrikoCreator.commands.CommandHistory
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.workspace.SessionState
import kotlinx.coroutines.flow.StateFlow

/**
 * Hands the window's menus and shortcuts ([LocalAppActions]) what they do in the workspace, for as long as it is shown:
 * the same as its toolbar's buttons, and only while those are enabled.
 *
 * @param onHistoryStep Undoes (true) or redoes (false), the sprite editor's draft first.
 */
@Composable
internal fun RegisterWorkspaceActions(
    uiState: WorkspaceUiState,
    sessionState: SessionState,
    isBuilding: Boolean,
    history: StateFlow<CommandHistory>,
    onHistoryStep: (isUndo: Boolean) -> Unit,
    onPanelToggled: (SidePanel) -> Unit,
    onPlay: () -> Unit,
    onStop: () -> Unit,
) {
    val appActions = LocalAppActions.current
    val workspace = remember { Any() }
    val commandHistory by history.collectAsState()
    val isAiEnabled = LocalIsAiEnabled.current
    val canUndo = uiState.spriteEditor?.canUndo == true || commandHistory.nextUndoCommandName != null
    val canRedo = uiState.spriteEditor?.canRedo == true || commandHistory.nextRedoCommandName != null
    SideEffect {
        appActions.setOfWorkspace(
            workspace = workspace,
            actions = buildMap {
                if (canUndo) put(AppAction.UNDO) { onHistoryStep(true) }
                if (canRedo) put(AppAction.REDO) { onHistoryStep(false) }
                put(AppAction.QUICK_OPEN, uiState::showQuickOpen)
                put(AppAction.FIND_IN_PROJECT, uiState::findInProject)
                if (isAiEnabled) put(AppAction.TOGGLE_AI) { onPanelToggled(SidePanel.AI) }
                put(AppAction.TOGGLE_SEARCH) { onPanelToggled(SidePanel.SEARCH) }
                put(AppAction.TOGGLE_VERSION_CONTROL) { onPanelToggled(SidePanel.VERSION_CONTROL) }
                if (sessionState == SessionState.Idle) {
                    if (!isBuilding) put(AppAction.PLAY, onPlay)
                } else {
                    put(AppAction.STOP, onStop)
                }
            },
        )
    }
    DisposableEffect(appActions, workspace) { onDispose { appActions.clearWorkspace(workspace) } }
}
