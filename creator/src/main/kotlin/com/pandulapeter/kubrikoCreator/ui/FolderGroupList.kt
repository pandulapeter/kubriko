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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.workspace.SidebarFolderExpansion
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_collapse_all
import kubriko.creator.generated.resources.action_expand_all
import kubriko.creator.generated.resources.action_more_options
import kubriko.creator.generated.resources.action_new_folder
import kubriko.creator.generated.resources.ic_create_new_folder
import kubriko.creator.generated.resources.ic_unfold_less
import kubriko.creator.generated.resources.ic_unfold_more
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The trees a [FolderGroupList] of [group] shows its folders in, by their [SidebarKeys].
 */
internal fun listedFolderTreesOf(group: FolderGroup): List<String> = listOf(SidebarKeys.treeOf("", group))

/**
 * The items of [group], which the sidebar doesn't list, beside the editor showing one of them: the sidebar's own tree of
 * folders, walked, named, dragged, and moved from the menus the same way, below a header that stays in view.
 *
 * @param pinnedName The item that was chosen, whose row is scrolled to and whose folders are opened as it changes, or null
 *   while the one shown is only the first of them.
 * @param none What is said while there are no items and no folders.
 * @param folderExpansion Where what is open is kept for the next session, if anywhere, and what it follows.
 * @param newItem The button making a new one, telling its name once it is made, which is then typed over in its row.
 */
@Composable
internal fun FolderGroupList(
    group: FolderGroup,
    state: FolderTreeGroupState,
    pinnedName: String?,
    none: StringResource,
    actions: FolderTreeActions,
    dragState: SidebarDragState,
    folderExpansion: SidebarFolderExpansion?,
    modifier: Modifier = Modifier,
    newItem: @Composable (onMade: (String) -> Unit) -> Unit,
) = Column(modifier) {
    val modules = remember(group, state) { listOf(SidebarModule(path = "", folderGroups = mapOf(group to state), resources = emptyMap(), resourceGroups = emptyList(), creatingGroups = setOf(group))) }
    val structure = remember(modules) { modules.map { it.withoutSelection() } }
    val outline = remember(structure) { SidebarOutline(structure.flatMap { it.outlineNodes(isGrouped = false) }) }
    val expansion = rememberSidebarExpansion(folderExpansion, outline, ::listedFolderTreesOf)
    val tree = remember(outline, expansion) { SidebarTree(outline, expansion, isFiltering = false) }
    val listState = rememberLazyListState()
    val walk = rememberSidebarWalk(listState)
    val naming = walk.naming
    val rows by rememberSidebarRows(modules, isGrouped = false, tree)
    val groupKey = SidebarKeys.folderGroup("", group)
    var isRevealingNewFolder by remember { mutableStateOf(false) }
    EndingLostNaming(naming, modules)
    LaunchedEffect(isRevealingNewFolder) {
        if (isRevealingNewFolder) listState.revealItem(newFolderKey(groupKey))
        isRevealingNewFolder = false
    }
    LaunchedEffect(modules, rows, naming.current) {
        // The list is built with its new rows only once this frame is laid out.
        withFrameNanos { }
        walk.settle()
    }
    val pinnedFolder = state.items.firstOrNull { it.first == pinnedName }?.second
    val isRestored = expansion.keptChoices != null
    RevealingSelection(
        reveal = remember(group, pinnedName, pinnedFolder, isRestored) {
            if (isRestored && pinnedName != null && pinnedFolder != null) groupItemRevealOf("", group, pinnedName, pinnedFolder) else null
        },
        tree = tree,
        walk = walk,
    )
    val menu = rememberRightClickMenuState()
    PanelHeader(
        modifier = Modifier.folderDropTarget(dragState, SidebarDragState.FolderKey(group, "")).rightClickMenu(menu),
        icon = group.icon,
        title = stringResource(group.title),
    ) {
        RowActionsButton(
            menu = menu,
            actions = listOf(
                ContextAction(stringResource(Res.string.action_new_folder), Res.drawable.ic_create_new_folder) {
                    naming.start(SidebarNaming.NewFolder(group, ""))
                    isRevealingNewFolder = true
                },
            ) + tree.subfolderActions(groupKey)?.let { folders ->
                listOf(
                    ContextAction(stringResource(Res.string.action_expand_all), Res.drawable.ic_unfold_more, onClick = folders.onExpandAll),
                    ContextAction(stringResource(Res.string.action_collapse_all), Res.drawable.ic_unfold_less, onClick = folders.onCollapseAll),
                )
            }.orEmpty(),
            label = Res.string.action_more_options,
        )
        newItem { name -> naming.start(SidebarNaming.RenamedItem(group, name)) }
    }
    if (state.items.isEmpty() && state.folders.isEmpty()) {
        Text(
            modifier = Modifier.padding(12.dp),
            text = stringResource(none),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    CompositionLocalProvider(LocalSidebarWalk provides walk, LocalSidebarMoving provides remember(modules, dragState) { SidebarMoving(modules, dragState) }) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().fillMaxHeight().walkedBy(walk, tree).scrolledWhileDraggedOver(listState, dragState),
            state = listState,
        ) {
            walk.onListBuilt(
                SidebarListScope(this, tree).apply {
                    folderTreeItems(modules.single(), group, headerKey = null, actions, dragState, tree, naming, rows) { SidebarFlash() }
                }.rows,
            )
        }
    }
}
