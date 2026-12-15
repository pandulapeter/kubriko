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
import com.pandulapeter.kubrikoCreator.commands.AiStep
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import kotlinx.coroutines.delay

/**
 * Goes to each Actor type, Manager type, or Scene the AI changes, while the user follows the AI. While the user works in
 * the center ([WorkspaceUiState.userActivity]), the newest such step waits in [WorkspaceUiState.pendingAiFollow] until
 * they stop for a moment, and is dropped once the AI changes something else.
 */
@Composable
internal fun FollowingAiSteps(
    followedAiStep: AiStep?,
    selection: WorkspaceSelection,
    uiState: WorkspaceUiState,
    isLeaveGuarded: () -> Boolean,
    onFollow: (AiStep) -> Unit,
) {
    val isAiEnabled by rememberUpdatedState(LocalIsAiEnabled.current)
    val isFollowing by rememberUpdatedState(LocalAiActivitySettings.current.isFollowing)
    val currentSelection by rememberUpdatedState(selection)
    val newestStep by rememberUpdatedState(followedAiStep)
    val currentIsLeaveGuarded by rememberUpdatedState(isLeaveGuarded)
    val follow by rememberUpdatedState(onFollow)
    val canGo = { step: AiStep -> isAiEnabled && isFollowing && step.selectionToFollow().let { it != null && it != currentSelection } && !currentIsLeaveGuarded() }
    val target = followedAiStep?.selectionToFollow()
    LaunchedEffect(followedAiStep?.id, target) {
        uiState.pendingAiFollow = null
        if (followedAiStep == null || !canGo(followedAiStep)) return@LaunchedEffect
        if (uiState.userActivity.isBusy()) uiState.pendingAiFollow = followedAiStep else follow(followedAiStep)
    }
    val pending = uiState.pendingAiFollow
    val lastInput = if (pending != null) uiState.userActivity.lastInputAt else null
    LaunchedEffect(pending, lastInput) {
        if (pending == null) return@LaunchedEffect
        delay(uiState.userActivity.remainingBusyInMillis())
        uiState.pendingAiFollow = null
        if (pending.id == newestStep?.id && canGo(pending)) follow(pending)
    }
}

/**
 * Shows what [step] changed in the center.
 */
internal fun SelectionController.follow(step: AiStep) {
    when (val target = step.selectionToFollow()) {
        is WorkspaceSelection.BlockType -> selectType(target.name)
        is WorkspaceSelection.Scene -> openScene(target.name)
        is WorkspaceSelection.Page -> openPage(target.name)
        is WorkspaceSelection.Document -> openDocument(target.path)
        is WorkspaceSelection.Sprite -> openSprite(target.path)
        WorkspaceSelection.CustomEvents -> openCustomEvents((step.target as? CommandTarget.CustomEvent)?.name)
        WorkspaceSelection.GameMap, WorkspaceSelection.None, null -> Unit
    }
}
