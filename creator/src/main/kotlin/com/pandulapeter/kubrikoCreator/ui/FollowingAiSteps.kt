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

/**
 * Goes to each Actor type, Manager type, or Scene the AI changes, while the user follows the AI.
 */
@Composable
internal fun FollowingAiSteps(
    selectionController: SelectionController,
    followedAiStep: AiStep?,
    selection: WorkspaceSelection,
) {
    val isAiEnabled by rememberUpdatedState(LocalIsAiEnabled.current)
    val isFollowing by rememberUpdatedState(LocalAiActivitySettings.current.isFollowing)
    val currentSelection by rememberUpdatedState(selection)
    val target = followedAiStep?.selectionToFollow()
    LaunchedEffect(followedAiStep?.id, target) {
        if (!isAiEnabled || !isFollowing || target == currentSelection || selectionController.isLeaveGuarded) return@LaunchedEffect
        when (target) {
            is WorkspaceSelection.BlockType -> selectionController.selectType(target.name)
            is WorkspaceSelection.Scene -> selectionController.openScene(target.name)
            is WorkspaceSelection.Page -> selectionController.openPage(target.name)
            is WorkspaceSelection.Document -> selectionController.openDocument(target.path)
            is WorkspaceSelection.Sprite -> selectionController.openSprite(target.path)
            WorkspaceSelection.CustomEvents -> selectionController.openCustomEvents((followedAiStep?.target as? CommandTarget.CustomEvent)?.name)
            WorkspaceSelection.None, null -> Unit
        }
    }
}
