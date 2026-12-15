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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.foundation.isFileNamedExactly
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.screenplay.MovedFiles
import com.pandulapeter.kubrikoCreator.ui.actorTypes.spriteLabel
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The image of the sprite [selection] shows, or null while the scan that found [resources] doesn't know it or it shows
 * none. One Kubriko Creator moved ([MovedFiles]) stays shown where it is now, with its changes ([SpriteEditorState]),
 * before the scan knows its new name. One that is gone from the disk and the scan is closed, and the console says when
 * that dropped changes, which can't be saved to a sprite that doesn't exist.
 */
@Composable
internal fun rememberOpenSpriteFile(
    context: CommandContext,
    selectionController: SelectionController,
    state: SpriteEditorState,
    selection: WorkspaceSelection,
    resources: Map<ResourceGroup, List<ProjectResource>>,
): File? {
    val path = (selection as? WorkspaceSelection.Sprite)?.path
    val listed = remember(resources) { SpriteFiles.of(resources) }.files[path]
    val imagesRevision by context.spriteImagesRevision.collectAsState()
    var shown by remember { mutableStateOf<ShownSpriteFile?>(null) }
    LaunchedEffect(path, resources, imagesRevision) {
        val current = shown?.takeIf { it.path == path } ?: if (path != null && listed != null) ShownSpriteFile(path, listed) else null
        shown = current
        if (current == null) return@LaunchedEffect
        val root = context.project.rootDirectory
        when (val whereabouts = withContext(Dispatchers.IO) { whereaboutsOf(current.file, root, context.movedFiles) }) {
            SpriteWhereabouts.There -> Unit
            is SpriteWhereabouts.Moved -> {
                shown = ShownSpriteFile(whereabouts.path, whereabouts.file)
                state.followSprite(current.path, whereabouts.path)
                selectionController.followSprite(current.path, whereabouts.path)
            }
            SpriteWhereabouts.Missing -> if (listed != null) {
                // Another source set's, or the same one, in which case the scan is behind and the next one tells.
                shown = ShownSpriteFile(current.path, listed)
            } else {
                if (state.hasChanges) context.report(ConsoleEntry.Status(WorkspaceStatus.SPRITE_CHANGES_DROPPED, isError = true, arguments = listOf(spriteLabel(current.path))))
                state.discard()
                selectionController.closeGoneSprite(current.path)
            }
        }
    }
    return shown?.takeIf { it.path == path }?.file ?: listed
}

/**
 * What tells the sprite at [path] apart from the one shown before it ([SpriteEditorState.identity]), which starts over for
 * another one.
 */
@Composable
internal fun SpriteEditorState.rememberIdentityOf(path: String): Any = remember(this, path) {
    showSprite(path)
    identity
}

private data class ShownSpriteFile(
    val path: String,
    val file: File,
)

/**
 * What became of the file of a sprite.
 */
internal sealed interface SpriteWhereabouts {
    data object There : SpriteWhereabouts

    /**
     * Kubriko Creator moved it to [file], which is [path] from its `composeResources` folder.
     */
    data class Moved(val path: String, val file: File) : SpriteWhereabouts

    data object Missing : SpriteWhereabouts
}

/**
 * What became of [file] of the project in [root], going by the disk first, then by [movedFiles]. While the project's whole
 * folder is gone (a drive unplugged), everything counts as where it was, since it may come back. Blocks.
 */
internal fun whereaboutsOf(file: File, root: File, movedFiles: MovedFiles): SpriteWhereabouts {
    if (file.isFileNamedExactly() || !root.isDirectory) return SpriteWhereabouts.There
    val moved = movedFiles.whereIs(file.relativeTo(root).invariantSeparatorsPath) ?: return SpriteWhereabouts.Missing
    val path = ResourceKind.pathFromComposeResources(moved) ?: return SpriteWhereabouts.Missing
    return File(root, moved).takeIf { it.isFileNamedExactly() }?.let { SpriteWhereabouts.Moved(path, it) } ?: SpriteWhereabouts.Missing
}
