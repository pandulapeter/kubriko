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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.kubrikoCreator.workspace.LastPanel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Opens the side panel the project was left with, and keeps in [lastPanel] which one is open from then on.
 *
 * Showing the AI panel starts a conversation if there is none, which may download the agent. So it opens by itself only once
 * [awaitConversation] returns, as it does for an agent that worked here before, and not at all if that takes so long that it
 * would open in the middle of the user's work.
 */
@Composable
internal fun KeepingTheOpenPanel(
    uiState: WorkspaceUiState,
    lastPanel: LastPanel,
    awaitConversation: suspend () -> Unit,
) {
    val currentAwaitConversation by rememberUpdatedState(awaitConversation)
    LaunchedEffect(uiState, lastPanel) {
        launch { snapshotFlow { uiState.openPanel }.collect { if (uiState.wasPanelSet) lastPanel.keep(it?.name) } }
        val name = lastPanel.awaitKept()
        val panel = SidePanel.entries.firstOrNull { it.name == name } ?: return@LaunchedEffect
        val canShow = panel != SidePanel.AI || withTimeoutOrNull(CONVERSATION_TIMEOUT_IN_MILLISECONDS) { currentAwaitConversation() } != null
        if (canShow) uiState.restorePanel(panel)
    }
}

private const val CONVERSATION_TIMEOUT_IN_MILLISECONDS = 3_000L
