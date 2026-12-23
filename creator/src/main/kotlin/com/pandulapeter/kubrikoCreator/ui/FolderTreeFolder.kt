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

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup

/**
 * A folder of [group]'s tree in [module], [indent] levels further in, or the field renaming it, followed by the field
 * naming a new folder in it while one is. While [isCreating], it is dragged into another folder of the group with
 * everything in it.
 *
 * @param groupKey The key of the group's tree ([SidebarKeys]), which the folder's own key is built from.
 */
@Composable
internal fun FolderTreeFolder(
    module: String,
    group: FolderGroup,
    groupKey: String,
    row: FolderTreeRow.Folder,
    indent: Int,
    isCreating: Boolean,
    actions: FolderTreeActions,
    dragState: SidebarDragState,
    tree: SidebarTree,
    naming: SidebarNamingState,
    modifier: Modifier = Modifier,
) = Column(modifier) {
    val key = SidebarKeys.folder(groupKey, row.path)
    if (isCreating && naming.current == SidebarNaming.RenamedFolder(group, row.path)) {
        SidebarNameField(
            group = group,
            isFolder = true,
            depth = row.depth + indent,
            initialName = row.name,
            rowKeyOf = { name -> SidebarKeys.folderRow(groupKey, FolderPaths.child(FolderPaths.parentOf(row.path), name)) },
            onName = { name -> actions.onRenameFolder(group, row.path, name) },
            naming = naming,
        )
    } else {
        val moved = SidebarDragState.Dragged(row.path, group, FolderPaths.parentOf(row.path), module, isFolder = true).takeIf { isCreating }
        SidebarFolderRow(
            moved = moved,
            modifier = Modifier.folderDropTarget(dragState, SidebarDragState.FolderKey(group, row.path, module)).then(if (moved != null) Modifier.sidebarDragSource(dragState, moved) else Modifier),
            name = row.name,
            depth = row.depth + indent,
            isExpanded = row.isExpanded,
            onToggle = { if (!dragState.isClickAfterDrag) tree.toggle(key) },
            actions = if (isCreating) {
                folderActions(
                    onNewFolder = {
                        tree.expand(key)
                        naming.start(SidebarNaming.NewFolder(group, row.path))
                    },
                    onRename = { naming.start(SidebarNaming.RenamedFolder(group, row.path)) },
                    onDelete = { actions.onDeleteFolder(group, row.path, row.isEmpty) },
                )
            } else {
                emptyList()
            },
            subfolderActions = tree.subfolderActions(key),
            hints = if (row.isExpanded) emptyList() else LocalHealthHints.current.ofFolder(group, row.path),
        )
    }
    if (isCreating && naming.current == SidebarNaming.NewFolder(group, row.path)) {
        SidebarNameField(
            group = group,
            isFolder = true,
            depth = row.depth + indent + 1,
            rowKeyOf = { name -> SidebarKeys.folderRow(groupKey, FolderPaths.child(row.path, name)) },
            onName = { name -> actions.onCreateFolder(group, FolderPaths.child(row.path, name)) },
            naming = naming,
        )
    }
}
