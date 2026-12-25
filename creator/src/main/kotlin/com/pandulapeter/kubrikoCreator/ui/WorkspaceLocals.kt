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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypesController
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantPanelModel
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.ui.actorTypes.LocalBlockTurning
import com.pandulapeter.kubrikoCreator.ui.actorTypes.LocalMyBlocks
import com.pandulapeter.kubrikoCreator.ui.actorTypes.LocalRefusedEdits
import com.pandulapeter.kubrikoCreator.ui.actorTypes.RefusedEdits
import com.pandulapeter.kubrikoCreator.ui.actorTypes.rememberBlockTurning
import com.pandulapeter.kubrikoCreator.ui.actorTypes.rememberMyBlocksAccess
import com.pandulapeter.kubrikoCreator.ui.assistant.LocalRunApprovals
import com.pandulapeter.kubrikoCreator.ui.assistant.LocalTranscriptLinks
import com.pandulapeter.kubrikoCreator.ui.assistant.LocalWritersRoom
import com.pandulapeter.kubrikoCreator.ui.assistant.rememberTranscriptLinks
import com.pandulapeter.kubrikoCreator.ui.assistant.rememberWritersRoom
import com.pandulapeter.kubrikoCreator.ui.screenplay.LocalBeatsOfPages
import com.pandulapeter.kubrikoCreator.ui.screenplay.LocalMentionedIn
import com.pandulapeter.kubrikoCreator.ui.screenplay.LocalPageReviews
import com.pandulapeter.kubrikoCreator.ui.screenplay.beatsOfPages
import com.pandulapeter.kubrikoCreator.ui.screenplay.rememberMentionedIn
import com.pandulapeter.kubrikoCreator.ui.screenplay.rememberPageReviews
import com.pandulapeter.kubrikoCreator.ui.settings.ProjectSettingsPage
import com.pandulapeter.kubrikoCreator.ui.story.LocalStorylineCreation
import com.pandulapeter.kubrikoCreator.ui.story.StorylineCreation
import com.pandulapeter.kubrikoCreator.workspace.ProjectLayout
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceCreation
import kotlinx.coroutines.flow.StateFlow

/**
 * Provides what the parts of the workspace read through composition locals around [content].
 *
 * @param health What about the game is worth a look, or null while that isn't worked out yet.
 * @param creation What makes the new things named in the sidebar.
 * @param outsideChanges Counts the times the project's files changed outside Kubriko Creator.
 * @param onUnexpectedProblem Told what went wrong opening hand-written code.
 */
@Composable
internal fun WorkspaceLocals(
    commands: CommandExecutor,
    selection: SelectionController,
    blockTypes: BlockTypesController?,
    resources: StateFlow<Map<ResourceGroup, List<ProjectResource>>>,
    layout: StateFlow<ProjectLayout>,
    health: StateFlow<List<HealthFinding>?>,
    outsideChanges: StateFlow<Int>,
    creation: WorkspaceCreation,
    assistant: AssistantPanelModel,
    uiState: WorkspaceUiState,
    onUnexpectedProblem: (Throwable) -> Unit,
    content: @Composable () -> Unit,
) {
    val rootDirectory = commands.context.project.rootDirectory
    val currentResources = resources.collectAsState().value
    val types = blockTypes?.types?.collectAsState()?.value.orEmpty()
    val gameSettings = rememberGameSettings(rootDirectory, commands.history, outsideChanges)
    CompositionLocalProvider(
        LocalDescriptionWriter provides rememberDescriptionWriter(assistant, uiState::showAssistant),
        LocalMentionedIn provides rememberMentionedIn(commands.context, selection),
        LocalHealthHints provides rememberHealthHints(health, blockTypes?.types),
        LocalWritersRoom provides rememberWritersRoom(uiState::showAssistant, assistant::startWritersRoom),
        LocalTranscriptLinks provides rememberTranscriptLinks(selection, blockTypes?.codeLocation, rootDirectory),
        LocalPlaceOpening provides rememberPlaceOpening(selection, blockTypes?.codeLocation, onOpenGameSettings = { uiState.showProjectSettings(ProjectSettingsPage.GAME) }),
        LocalPlaceTypes provides rememberPlaceTypes(blockTypes),
        LocalPageReviews provides rememberPageReviews(assistant.chats, commands.turns),
        LocalRunApprovals provides commands.runApprovals,
        LocalHistoryKeys provides rememberHistoryKeys(uiState.spriteEditor, commands),
        LocalBeatsOfPages provides remember(types) { beatsOfPages(types) },
        LocalBlockTurning provides rememberBlockTurning(commands.context),
        LocalMyBlocks provides rememberMyBlocksAccess(commands),
        LocalBeatPlaying provides uiState::startFromBeat,
        LocalUsageFinder provides uiState::findUsages,
        LocalGameSettings provides gameSettings,
        LocalWorkspaceStart provides rememberWorkspaceStart(types, currentResources, layout.collectAsState().value, gameSettings, selection, uiState.newItemRequest),
        LocalStorylineCreation provides remember(creation, uiState) { StorylineCreation(ask = uiState.newItemRequest::requestStoryline, create = creation::createStoryline) },
        LocalOpenEdits provides selection.openEdits,
        LocalRefusedEdits provides remember(commands) { RefusedEdits() },
        LocalNewActorSprites provides rememberNewActorSprites(commands, selection, uiState.spriteEditor),
        *kotlinLocals(currentResources, blockTypes, rootDirectory, onUnexpectedProblem),
        content = content,
    )
}
