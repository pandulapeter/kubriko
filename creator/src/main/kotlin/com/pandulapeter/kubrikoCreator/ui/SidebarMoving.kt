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
import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.actors.withParents
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.ui.components.ChoicePopover
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenuState
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_move_to_folder
import kubriko.creator.generated.resources.ic_folder_open
import kubriko.creator.generated.resources.move_to_folder_none
import kubriko.creator.generated.resources.move_to_folder_project
import kubriko.creator.generated.resources.move_to_folder_top
import org.jetbrains.compose.resources.stringResource

/**
 * The sidebar's [SidebarMoving], or null for a row shown elsewhere.
 */
internal val LocalSidebarMoving = staticCompositionLocalOf<SidebarMoving?> { null }

/**
 * Moving the sidebar's rows from their menus, to every folder of [modules] a drag could drop them in ([dragState]), whether
 * or not the sidebar shows it now.
 */
internal class SidebarMoving(
    private val modules: List<SidebarModule>,
    private val dragState: SidebarDragState,
) {

    /**
     * The folders [moved] can be moved to, the one holding all of its group's first, without the one it is in, itself, and
     * those in it.
     */
    fun foldersFor(moved: SidebarDragState.Dragged): List<MoveTarget> = targetsOf(moved.group, moved.module)
        .filterNot { it.path == moved.folder || (moved.isFolder && FolderPaths.isWithin(it.path, moved.name)) }

    fun move(moved: SidebarDragState.Dragged, target: MoveTarget) = dragState.move(moved, target.path)

    private fun targetsOf(group: FolderGroup?, modulePath: String): List<MoveTarget> {
        if (group == null) {
            val folders = modules.flatMap { module ->
                listOf(module.path) + module.documents.mapTo(HashSet(), module::documentFolderOf).withParents().map(module::documentFolderPath)
            }
            return listOf(MoveTarget("", shownPath = "")) + folders.filterTo(sortedSetOf()) { it.isNotEmpty() }.map { MoveTarget(it, it) }
        }
        val state = modules.firstOrNull { it.path == modulePath }?.let { module ->
            module.folderGroups[group] ?: module.resourceTrees.entries.firstOrNull { it.key.folderGroup == group }?.value
        } ?: return emptyList()
        val folders = (state.folders + state.items.map { it.second }).withParents()
            .filter { it.isNotEmpty() && (state.root.isEmpty() || (it != state.root && FolderPaths.isWithin(it, state.root))) }
        return listOf(MoveTarget(state.root, shownPath = "")) + folders.map { MoveTarget(it, if (state.root.isEmpty()) it else it.removePrefix(state.root + "/")) }
    }

    /**
     * A folder by its [path], shown as [shownPath], which is empty for the one holding everything its group shows.
     */
    data class MoveTarget(
        val path: String,
        val shownPath: String,
    )
}

/**
 * These actions of a row with one more, before those that delete, that asks for a folder to move it to ([MoveToFolderPopover]).
 */
@Composable
internal fun List<ContextAction>.withMoveToFolder(onClick: () -> Unit): List<ContextAction> {
    val action = ContextAction(stringResource(Res.string.action_move_to_folder), Res.drawable.ic_folder_open, onClick = onClick)
    val index = indexOfFirst { it.isDestructive }.takeIf { it >= 0 } ?: size
    return take(index) + action + drop(index)
}

/**
 * Asks which folder [moved] goes to, while [state] is open.
 */
@Composable
internal fun MoveToFolderPopover(
    state: RightClickMenuState,
    moved: SidebarDragState.Dragged,
    moving: SidebarMoving,
) {
    if (!state.isOpen) return
    val folders = moving.foldersFor(moved)
    ChoicePopover(
        state = state,
        options = folders,
        optionText = { folder ->
            folder.shownPath.ifEmpty { stringResource(if (moved.group == null) Res.string.move_to_folder_project else Res.string.move_to_folder_top) }
        },
        onSelected = { moving.move(moved, it) },
        hint = if (folders.isEmpty()) stringResource(Res.string.move_to_folder_none) else null,
        optionIcon = { Res.drawable.ic_folder_open },
    )
}
