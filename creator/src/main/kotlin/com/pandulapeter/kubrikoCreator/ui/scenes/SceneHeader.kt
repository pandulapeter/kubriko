/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.actorTypes.RenamableName
import com.pandulapeter.kubrikoCreator.ui.actorTypes.rememberRenamableNameState
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.AccentIcon
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.HeaderDivider
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_close_scene
import kubriko.creator.generated.resources.action_delete_scene
import kubriko.creator.generated.resources.action_hide_scene_actors
import kubriko.creator.generated.resources.action_more_options
import kubriko.creator.generated.resources.action_play_from_scene
import kubriko.creator.generated.resources.action_reload_scene
import kubriko.creator.generated.resources.action_rename_scene
import kubriko.creator.generated.resources.action_show_scene_actors
import kubriko.creator.generated.resources.action_snap_to_grid
import kubriko.creator.generated.resources.action_stop_snapping_to_grid
import kubriko.creator.generated.resources.action_zoom_in
import kubriko.creator.generated.resources.action_zoom_out
import kubriko.creator.generated.resources.action_zoom_to_fit
import kubriko.creator.generated.resources.ic_close
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.ic_fit_screen
import kubriko.creator.generated.resources.ic_grid
import kubriko.creator.generated.resources.ic_list
import kubriko.creator.generated.resources.ic_play
import kubriko.creator.generated.resources.ic_refresh
import kubriko.creator.generated.resources.ic_scene
import kubriko.creator.generated.resources.ic_settings
import kubriko.creator.generated.resources.ic_zoom_in
import kubriko.creator.generated.resources.ic_zoom_out
import kubriko.creator.generated.resources.new_scene_hint
import kubriko.creator.generated.resources.scene_settings_title
import kubriko.creator.generated.resources.scene_updating
import org.jetbrains.compose.resources.stringResource

/**
 * The line over an open Scene: its name, renamed in place, and whether it shows older classes, then what can be done with it
 * in groups (its Actors, with [sceneTools], the grid and the edges, and the view), playing the game from it, the rest in a
 * menu, and closing it.
 */
@Composable
internal fun SceneHeader(
    sceneName: String,
    onRename: (newName: String) -> Rejection?,
    isOutdated: Boolean,
    isWaitingForApproval: Boolean,
    isUpdating: Boolean,
    onZoom: (factor: Float) -> Unit,
    onZoomToFit: () -> Unit,
    isActorListShown: Boolean,
    onActorListToggled: () -> Unit,
    isSnapping: Boolean,
    onSnappingToggled: () -> Unit,
    sceneTools: @Composable () -> Unit,
    onPlay: () -> Unit,
    onReload: () -> Unit,
    onOpenSettings: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth().height(40.dp).padding(start = 12.dp, end = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    AccentIcon(
        icon = Res.drawable.ic_scene,
        accent = Accent.SCENE,
    )
    SceneStatus(
        modifier = Modifier.weight(1f),
        sceneName = sceneName,
        onRename = onRename,
        isOutdated = isOutdated,
        isWaitingForApproval = isWaitingForApproval,
        isUpdating = isUpdating,
        onReload = onReload,
    )
    HeaderDivider()
    IconActionButton(
        icon = Res.drawable.ic_list,
        label = if (isActorListShown) Res.string.action_hide_scene_actors else Res.string.action_show_scene_actors,
        onClick = onActorListToggled,
        tint = if (isActorListShown) MaterialTheme.colorScheme.primary else LocalContentColor.current,
    )
    sceneTools()
    HeaderDivider()
    IconActionButton(
        icon = Res.drawable.ic_grid,
        label = if (isSnapping) Res.string.action_stop_snapping_to_grid else Res.string.action_snap_to_grid,
        onClick = onSnappingToggled,
        tint = if (isSnapping) MaterialTheme.colorScheme.primary else LocalContentColor.current,
    )
    SceneEdgesButton()
    HeaderDivider()
    IconActionButton(icon = Res.drawable.ic_zoom_out, label = Res.string.action_zoom_out, onClick = { onZoom(1f / ZOOM_STEP) })
    IconActionButton(icon = Res.drawable.ic_zoom_in, label = Res.string.action_zoom_in, onClick = { onZoom(ZOOM_STEP) })
    IconActionButton(icon = Res.drawable.ic_fit_screen, label = Res.string.action_zoom_to_fit, onClick = onZoomToFit)
    HeaderDivider()
    IconActionButton(icon = Res.drawable.ic_play, label = Res.string.action_play_from_scene, onClick = onPlay, tint = Accent.ACTION.color)
    RowActionsButton(
        menu = rememberRightClickMenuState(),
        actions = listOf(
            ContextAction(stringResource(Res.string.action_reload_scene), Res.drawable.ic_refresh, onClick = onReload),
            ContextAction(stringResource(Res.string.scene_settings_title), Res.drawable.ic_settings, onClick = onOpenSettings),
            ContextAction(stringResource(Res.string.action_delete_scene), Res.drawable.ic_delete, isDestructive = true, isSeparated = true, onClick = onDelete),
        ),
        label = Res.string.action_more_options,
    )
    IconActionButton(icon = Res.drawable.ic_close, label = Res.string.action_close_scene, onClick = onClose)
}

/**
 * The Scene's name, and whether it shows older classes or is being updated, each cut short with an ellipsis rather than
 * pushing the header's buttons away. The note about the older classes has the room the name leaves, at least two
 * thirds unless the name is being typed, or is an icon where that would still leave only a word or two of it.
 */
@Composable
private fun SceneStatus(
    sceneName: String,
    onRename: (newName: String) -> Rejection?,
    isOutdated: Boolean,
    isWaitingForApproval: Boolean,
    isUpdating: Boolean,
    onReload: () -> Unit,
    modifier: Modifier = Modifier,
) = BoxWithConstraints(modifier) {
    val isNoteShort = maxWidth < SHORTEST_WIDTH_WITH_NOTE
    val longestNameBesideNote = maxWidth / 3
    val name = FolderPaths.nameOf(sceneName)
    val renaming = rememberRenamableNameState(name)
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RenamableName(
            modifier = if (isOutdated && !isNoteShort && !renaming.isRenaming) Modifier.widthIn(max = longestNameBesideNote) else Modifier.weight(1f, fill = false),
            name = name,
            state = renaming,
            shownName = sceneName,
            placeholder = Res.string.new_scene_hint,
            renameLabel = Res.string.action_rename_scene,
            onRename = { onRename(it)?.toFieldError() },
            style = MaterialTheme.typography.titleSmall,
        )
        if (isOutdated) {
            SceneOutdatedNote(
                modifier = (if (isNoteShort) Modifier else Modifier.weight(1f, fill = false)).padding(start = 8.dp),
                isWaitingForApproval = isWaitingForApproval,
                isShort = isNoteShort,
                onReload = onReload,
            )
        }
        if (isUpdating) {
            Text(
                modifier = Modifier.padding(start = 8.dp),
                text = stringResource(Res.string.scene_updating),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

private val SHORTEST_WIDTH_WITH_NOTE = 440.dp
private const val ZOOM_STEP = 1.25f
