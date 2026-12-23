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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.commands.AiStep
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.mcp.AiActivityBar
import com.pandulapeter.kubrikoCreator.ui.settings.ProjectSettingsPage
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import com.pandulapeter.kubrikoCreator.workspace.GameStartWait
import java.io.File

/**
 * The bars under the workspace's toolbar: the AI's activity, that the game waits to start, that the project's folder is gone,
 * why the project can't be changed, what about its settings keeps the game from starting, its template upgrade, and its
 * generated files changed by hand.
 *
 * @param gameStartWait What the game the user started waits for, if it does.
 * @param isGamePlaying Whether the game that one takes the place of still plays.
 * @param goneFolder The project's folder, while it is gone (deleted, or moved while open).
 * @param onOpenProject Opens a project, closing this one first: where the gone folder was moved, once the user locates it.
 * @param readOnlyReason Why the project may not be changed, if it may not.
 * @param isUpgradeNeeded Whether the project's template files can be upgraded.
 * @param generatedFiles The generated files every project has that were changed by hand.
 */
@Composable
internal fun WorkspaceNotices(
    uiState: WorkspaceUiState,
    aiSteps: List<AiStep>,
    gameStartWait: GameStartWait?,
    isGamePlaying: Boolean,
    onPlayNow: () -> Unit,
    onPlayOnceAssistantIsDone: () -> Unit,
    onStop: () -> Unit,
    goneFolder: File?,
    onOpenProject: (File) -> Unit,
    onCloseProject: () -> Unit,
    readOnlyReason: Rejection?,
    isUpgradeNeeded: Boolean,
    generatedFiles: GeneratedFilesChangedByHand,
) {
    val aiActivitySettings = LocalAiActivitySettings.current
    AiActivityBar(
        steps = aiSteps,
        isFollowing = aiActivitySettings.isFollowing,
        onFollowingChange = aiActivitySettings.onFollowingChange,
        isFollowingPaused = aiActivitySettings.isFollowing && uiState.pendingAiFollow != null,
        onGoToPausedStep = uiState.userActivity::forget,
        onClick = uiState::showAiPanel,
    )
    val shownGameStartWait = rememberLast(gameStartWait?.let { it to isGamePlaying })
    AnimatedVisibility(
        visible = gameStartWait != null,
        enter = NoticeEnter,
        exit = NoticeExit,
    ) {
        shownGameStartWait?.let { (wait, isPlaying) ->
            GameStartWaitingNotice(wait, isPlaying, onPlayNow = onPlayNow, onPlayOnceAssistantIsDone = onPlayOnceAssistantIsDone, onStop = onStop)
        }
    }
    val shownGoneFolder = rememberLast(goneFolder)
    AnimatedVisibility(
        visible = goneFolder != null,
        enter = NoticeEnter,
        exit = NoticeExit,
    ) {
        shownGoneFolder?.let { ProjectFolderGoneNotice(folder = it, onLocate = onOpenProject, onCloseProject = onCloseProject) }
    }
    val shownReadOnlyReason = rememberLast(readOnlyReason)
    AnimatedVisibility(
        visible = readOnlyReason != null,
        enter = NoticeEnter,
        exit = NoticeExit,
    ) {
        shownReadOnlyReason?.let { ReadOnlyProjectNotice(reason = it) }
    }
    val settingsFindings = LocalHealthHints.current.ofPlace(HealthFindingPlace.GameSettings)
    val shownSettingsFindings = rememberLast(settingsFindings.takeIf { it.isNotEmpty() }) ?: settingsFindings
    AnimatedVisibility(
        visible = settingsFindings.isNotEmpty(),
        enter = NoticeEnter,
        exit = NoticeExit,
    ) {
        GameSettingsNotice(findings = shownSettingsFindings, onOpenSettings = { uiState.showProjectSettings(ProjectSettingsPage.GAME) })
    }
    AnimatedVisibility(
        visible = isUpgradeNeeded && !uiState.isUpgradeNoticeDismissed,
        enter = NoticeEnter,
        exit = NoticeExit,
    ) {
        ProjectUpgradeNotice(
            onReview = uiState::reviewUpgrade,
            onDismiss = uiState::dismissUpgradeNotice,
        )
    }
    val changedFiles = generatedFiles.names
    val shownChangedFiles = rememberLast(changedFiles.takeIf { it.isNotEmpty() }) ?: changedFiles
    AnimatedVisibility(
        visible = changedFiles.any { it !in uiState.dismissedGeneratedFiles },
        enter = NoticeEnter,
        exit = NoticeExit,
    ) {
        GeneratedCodeNotice(
            files = shownChangedFiles,
            onDiscard = generatedFiles.onDiscard,
            onDismiss = { uiState.dismissGeneratedFilesNotice(changedFiles) },
        )
    }
}

private val NoticeEnter = expandVertically(CreatorMotion.medium()) + fadeIn(CreatorMotion.medium())

private val NoticeExit = shrinkVertically(CreatorMotion.medium()) + fadeOut(CreatorMotion.short())
