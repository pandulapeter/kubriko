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
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_find_usages
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.ic_search
import org.jetbrains.compose.resources.stringResource

/**
 * The sprites, sounds, or music of [module] ([group]) as a tree of their folders ([SidebarModule.resourceTrees]),
 * [indent] levels in, after the field naming a new folder at the group's top while one is. While [isChangeable] (the
 * module new files go to), its folders offer a new folder, Rename, and Delete, and its files Rename and Delete, and a
 * file dragged onto a folder, or onto any row, moves into that row's folder, as the groups with folders do; another
 * module's are only shown, and so are the images the game doesn't take for sprites, with the folder they are in.
 *
 * @param rows The rows of every tree ([SidebarRows]), worked out outside the list's builder.
 */
internal fun SidebarListScope.resourceTreeItems(
    module: SidebarModule,
    group: ResourceGroup,
    indent: Int,
    isChangeable: Boolean,
    actions: FolderTreeActions,
    dragState: SidebarDragState,
    tree: SidebarTree,
    rows: SidebarRows,
    naming: SidebarNamingState,
) {
    val folderGroup = group.folderGroup ?: return
    val state = module.resourceTrees[group] ?: return
    val groupKey = SidebarKeys.resourceGroup(module.path, group)
    if (isChangeable && naming.current == SidebarNaming.NewFolder(folderGroup, state.root)) {
        passedOver(key = "$groupKey-new-folder") {
            SidebarNameField(
                modifier = sidebarItemMotion(),
                group = folderGroup,
                isFolder = true,
                depth = indent,
                rowKeyOf = { name -> SidebarKeys.folderRow(groupKey, FolderPaths.child(state.root, name)) },
                onName = { name -> actions.onCreateFolder(folderGroup, FolderPaths.child(state.root, name)) },
                naming = naming,
            )
        }
    }
    val groupRows = rows.resourceTreeOf(module, group, tree) ?: return
    treeRows(
        items = groupRows.rows,
        parent = groupKey,
        key = { it.rowKey(groupKey) },
        depthOf = { it.depth },
        treeKeyOf = { row -> (row as? FolderTreeRow.Folder)?.let { SidebarKeys.folder(groupKey, it.path) } },
    ) { row ->
        when (row) {
            is FolderTreeRow.Folder -> FolderTreeFolder(
                modifier = sidebarItemMotion(),
                module = module.path,
                group = folderGroup,
                groupKey = groupKey,
                row = row,
                indent = indent,
                isCreating = isChangeable,
                actions = actions,
                dragState = dragState,
                tree = tree,
                naming = naming,
            )
            is FolderTreeRow.Item -> ResourceTreeItem(
                modifier = sidebarItemMotion(),
                module = module.path,
                group = folderGroup,
                groupKey = groupKey,
                row = row,
                indent = indent,
                folder = groupRows.folderOfItem[row.name].orEmpty(),
                isChangeable = isChangeable,
                isRenaming = naming.current == SidebarNaming.RenamedItem(folderGroup, row.name),
                isSelected = row.name == state.selectedName,
                actions = actions,
                dragState = dragState,
                naming = naming,
            )
        }
    }
}

/**
 * A file of [group]'s tree in [module], by its path from `composeResources` (or for an image the game doesn't take for a
 * sprite, from the project's root, which is only shown), in [folder], [indent] levels further in, or the field renaming
 * it while [isRenaming]. A sprite opens in the sprite editor when clicked, and is lit up while it is open ([isSelected]).
 */
@Composable
private fun ResourceTreeItem(
    module: String,
    group: FolderGroup,
    groupKey: String,
    row: FolderTreeRow.Item,
    indent: Int,
    folder: String,
    isChangeable: Boolean,
    isRenaming: Boolean,
    isSelected: Boolean,
    actions: FolderTreeActions,
    dragState: SidebarDragState,
    naming: SidebarNamingState,
    modifier: Modifier = Modifier,
) {
    val isOwnFile = ResourceKind.of(row.name) != null
    val isEditable = ResourceKind.of(row.name) == ResourceKind.SPRITE
    val canChange = isChangeable && isOwnFile
    if (canChange && isRenaming) {
        SidebarNameField(
            modifier = modifier,
            group = group,
            isFolder = false,
            depth = row.depth + indent,
            initialName = ResourceKind.nameOf(row.name),
            rowKeyOf = { name -> SidebarKeys.itemRow(groupKey, ResourceKind.renamed(row.name, name)) },
            onName = { name -> actions.onRenameItem(group, row.name, name) },
            naming = naming,
        )
    } else {
        val moved = SidebarDragState.Dragged(row.name, group, folder, module)
        SidebarItem(
            moved = moved.takeIf { canChange },
            modifier = if (canChange) {
                modifier
                    .itemDropTarget(dragState, SidebarDragState.FolderKey(group, folder, module), id = Triple(module, group, row.name))
                    .sidebarDragSource(dragState, moved)
            } else {
                modifier
            },
            icon = group.icon,
            accent = Accent.CODE,
            text = FolderPaths.nameOf(row.name),
            detail = if (!isOwnFile) otherImageDetailOf(row.name) else null,
            depth = row.depth + indent,
            isSelected = isSelected,
            onClick = if (isEditable) {
                { if (isSelected) actions.onSelectionCleared() else actions.onSelected(group, row.name) }
            } else {
                null
            },
            actions = if (canChange) {
                listOf(
                    ContextAction(stringResource(Res.string.action_find_usages), Res.drawable.ic_search) { actions.onFindUsages(group, row.name) },
                    renameAction { naming.start(SidebarNaming.RenamedItem(group, row.name)) },
                    ContextAction(stringResource(group.deleteItemLabel), Res.drawable.ic_delete, isDestructive = true) { actions.onDeleteItem(group, row.name) },
                )
            } else {
                emptyList()
            },
        )
    }
}
