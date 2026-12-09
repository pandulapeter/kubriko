/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.sprites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.actorTypes.spriteLabel
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.MenuButtonFace
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenu
import com.pandulapeter.kubrikoCreator.ui.components.rememberMenuAnchor
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_save
import kubriko.creator.generated.resources.ic_fit_screen
import kubriko.creator.generated.resources.ic_zoom_in
import kubriko.creator.generated.resources.ic_zoom_out
import kubriko.creator.generated.resources.sprite_editor_every_frame
import kubriko.creator.generated.resources.sprite_editor_image
import kubriko.creator.generated.resources.sprite_editor_zoom
import kubriko.creator.generated.resources.sprite_editor_zoom_fit
import kubriko.creator.generated.resources.sprite_editor_zoom_in
import kubriko.creator.generated.resources.sprite_editor_zoom_out
import org.jetbrains.compose.resources.stringResource

/**
 * Above the sprite editor's canvas: the sprite's name, the zoom, the Image menu, whose operations change the frame shown or, checked in it, every frame, and saving.
 *
 * @param onSave Saves the changes the editor holds, offered while it holds some.
 */
@Composable
internal fun SpriteEditorToolbar(
    path: String,
    frameCount: Int,
    state: SpriteEditorState,
    onImageAction: (SpriteImageAction) -> Unit,
    onFit: () -> Unit,
    onSave: () -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
) {
    Text(
        modifier = Modifier.weight(1f, fill = false),
        text = spriteLabel(path),
        style = MaterialTheme.typography.titleSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Spacer(Modifier.weight(1f))
    IconActionButton(icon = Res.drawable.ic_zoom_out, label = Res.string.sprite_editor_zoom_out, onClick = state::zoomOut)
    Text(stringResource(Res.string.sprite_editor_zoom, state.zoom), style = MaterialTheme.typography.bodySmall)
    IconActionButton(icon = Res.drawable.ic_zoom_in, label = Res.string.sprite_editor_zoom_in, onClick = state::zoomIn)
    IconActionButton(icon = Res.drawable.ic_fit_screen, label = Res.string.sprite_editor_zoom_fit, onClick = onFit)
    SpriteImageMenu(
        isEveryFrame = if (frameCount > 1) state.isEveryFrame else null,
        onEveryFrameChange = { state.isEveryFrame = it },
        onImageAction = onImageAction,
    )
    Button(
        modifier = Modifier.heightIn(min = 32.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        enabled = state.hasChanges,
        onClick = onSave,
    ) {
        Text(stringResource(Res.string.action_save))
    }
}

/**
 * The Image menu: its operations, then, for a sheet of several frames ([isEveryFrame] not null), whether they change
 * every frame or only the one shown.
 */
@Composable
private fun SpriteImageMenu(
    isEveryFrame: Boolean?,
    onEveryFrameChange: (Boolean) -> Unit,
    onImageAction: (SpriteImageAction) -> Unit,
) = Box {
    val menu = rememberRightClickMenuState()
    val anchor = rememberMenuAnchor(menu)
    Box(anchor.modifier) {
        MenuButtonFace(label = stringResource(Res.string.sprite_editor_image), onClick = anchor::open)
    }
    val operations = SpriteImageAction.entries.map { action -> ContextAction(label = stringResource(action.title)) { onImageAction(action) } }
    val scope = isEveryFrame?.let { ContextAction(label = stringResource(Res.string.sprite_editor_every_frame), isChecked = it, isSeparated = true) { onEveryFrameChange(!it) } }
    RightClickMenu(state = menu, actions = operations + listOfNotNull(scope))
}
