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
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.actorTypes.SpriteChoices
import com.pandulapeter.kubrikoCreator.ui.cast.CastEditor
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.customEvents.CustomEventsEditor
import com.pandulapeter.kubrikoCreator.workspace.Reveal
import com.pandulapeter.kubrikoCreator.workspace.SidebarFolderExpansion

/**
 * The editor of what every type's Blocks name besides the types: the cast ([isCast]), or the custom Events.
 */
@Composable
internal fun SharedDefinitionsEditor(
    isCast: Boolean,
    vocabulary: ProjectVocabulary,
    types: List<BlockTypeDefinition>,
    sprites: SpriteChoices,
    audioFiles: AudioFiles?,
    sceneNames: List<String>,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
    panelLayout: PanelLayout,
    onTypeSelected: (String) -> Unit,
    revealed: Reveal?,
    dragState: SidebarDragState,
    customEventsExpansion: SidebarFolderExpansion?,
    modifier: Modifier = Modifier,
) = if (isCast) {
    CastEditor(
        modifier = modifier,
        vocabulary = vocabulary,
        types = types,
        sprites = sprites,
        audioFiles = audioFiles,
        sceneNames = sceneNames,
        onCommand = onCommand,
        onCommandIfValid = onCommandIfValid,
        panelLayout = panelLayout,
        onTypeSelected = onTypeSelected,
        revealed = revealed,
    )
} else {
    CustomEventsEditor(
        modifier = modifier,
        vocabulary = vocabulary,
        types = types,
        onCommand = onCommand,
        onCommandIfValid = onCommandIfValid,
        panelLayout = panelLayout,
        onTypeSelected = onTypeSelected,
        dragState = dragState,
        revealed = revealed,
        folderExpansion = customEventsExpansion,
    )
}
