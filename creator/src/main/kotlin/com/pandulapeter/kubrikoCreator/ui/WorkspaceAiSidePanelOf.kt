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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantController
import com.pandulapeter.kubrikoCreator.commands.AiStep
import com.pandulapeter.kubrikoCreator.mcp.McpController
import com.pandulapeter.kubrikoCreator.mcp.clients.AiClientsController
import com.pandulapeter.kubrikoCreator.ui.components.PanelRow
import com.pandulapeter.kubrikoCreator.ui.components.PanelWidthState
import com.pandulapeter.kubrikoCreator.workspace.SessionState
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceController
import com.pandulapeter.kubrikoCreator.workspace.captureGameScreen

/**
 * Hands the AI panel what it shows and does from [controller] and [assistant].
 */
@Composable
internal fun WorkspaceAiSidePanelOf(
    controller: WorkspaceController,
    uiState: WorkspaceUiState,
    mcp: McpController,
    aiClients: AiClientsController,
    assistant: AssistantController,
    aiSteps: List<AiStep>,
    openSceneName: String?,
    selectedBlockType: BlockTypeDefinition?,
    sessionState: SessionState,
    width: PanelWidthState,
    row: PanelRow,
) = WorkspaceAiSidePanel(
    uiState = uiState,
    mcp = mcp,
    aiClients = aiClients,
    assistant = assistant,
    acceptsImages = assistant.acceptsImages,
    console = controller.console,
    aiSteps = aiSteps,
    openSceneName = openSceneName,
    selectedBlockType = selectedBlockType,
    sessionState = sessionState,
    onTypeSelected = { controller.selection.selectType(it) },
    onSceneSelected = { controller.selection.openScene(it) },
    onPageSelected = controller.selection::openPage,
    onDocumentSelected = controller.selection::openDocument,
    onCustomEventSelected = controller.selection::openCustomEvents,
    onGameMapSelected = controller.selection::openGameMap,
    captureScreen = controller::captureGameScreen,
    width = width,
    screenplayOffer = controller.screenplayOffer,
    questions = controller.commands.context.questions,
    row = row,
)
