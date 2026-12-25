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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.node.Ref
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.actors.StandIn
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection

/**
 * Where the sidebar lists what the center shows: the row of [rowKey], listed while everything of [openedKeys] is open.
 */
internal data class SidebarReveal(
    val rowKey: String,
    val openedKeys: List<String>,
)

/**
 * Where [selection] is among [modules], each under a band of its own when [isGrouped], or null when none of them lists it.
 */
internal fun sidebarRevealOf(selection: WorkspaceSelection, modules: List<SidebarModule>, isGrouped: Boolean): SidebarReveal? {
    fun revealIn(module: SidebarModule, rowKey: String, groupKeys: List<String> = emptyList()): SidebarReveal {
        val parents = modules.associate { it.path to it.parent }
        val bands = if (isGrouped) generateSequence(module.path) { parents[it] }.map(SidebarKeys::module).toList() else emptyList()
        return SidebarReveal(rowKey, bands + groupKeys)
    }
    fun itemIn(groups: List<FolderGroup>, name: String): SidebarReveal? = modules.firstNotNullOfOrNull { module ->
        groups.firstNotNullOfOrNull { group ->
            module.folderGroups[group]?.items?.firstOrNull { it.first == name }?.let { (_, folder) ->
                val (rowKey, openedKeys) = groupItemRevealOf(module.path, group, name, folder)
                revealIn(module, rowKey, openedKeys)
            }
        }
    }
    fun gameRow(row: SidebarFixedRow): SidebarReveal? = modules.firstOrNull { row in it.gameRows }?.let { module ->
        val groupKey = SidebarKeys.game(module.path)
        revealIn(module, SidebarKeys.itemRow(groupKey, row.name), listOf(groupKey))
    }
    return when (selection) {
        WorkspaceSelection.None -> null
        is WorkspaceSelection.BlockType -> when (StandIn.called(selection.name)) {
            StandIn.PROJECT_BLOCKS -> modules.firstOrNull { SidebarFixedRow.SHARED_CUSTOM_BLOCKS in it.fixedRows }?.let { module ->
                revealIn(module, SidebarKeys.sharedCustomBlocksRow(SidebarKeys.folderGroup(module.path, FolderGroup.ACTOR_TYPES)))
            }
            StandIn.CONVERSATIONS -> gameRow(SidebarFixedRow.CONVERSATIONS)
            null -> itemIn(TYPE_GROUPS, selection.name)
        }
        is WorkspaceSelection.Scene -> itemIn(listOf(FolderGroup.SCENES), selection.name)
        is WorkspaceSelection.Page -> itemIn(listOf(FolderGroup.PAGES), selection.name)
        is WorkspaceSelection.Document -> modules.firstOrNull { selection.path in it.documents }?.let { module ->
            val groupKey = SidebarKeys.documents(module.path)
            revealIn(module, SidebarKeys.itemRow(groupKey, selection.path), folderKeys(groupKey, module.folderOf(selection.path)))
        }
        is WorkspaceSelection.Code -> modules.firstNotNullOfOrNull { module ->
            val kotlinFiles = module.resources[ResourceGroup.KOTLIN].orEmpty()
            val groupKey = SidebarKeys.resourceGroup(module.path, ResourceGroup.KOTLIN)
            if (module.resources[ResourceGroup.OTHER].orEmpty().any { it.relativePath == selection.path }) {
                val otherKey = SidebarKeys.resourceGroup(module.path, ResourceGroup.OTHER)
                revealIn(module, SidebarKeys.itemRow(otherKey, selection.path), listOf(otherKey) + folderKeys(otherKey, module.folderOf(selection.path)))
            } else if (kotlinFiles.none { it.relativePath == selection.path }) {
                null
            } else {
                revealIn(module, SidebarKeys.folder(groupKey, selection.path), listOf(groupKey) + kotlinFolderKeysOf(selection.path, kotlinFiles, module.kotlinRootPackage).map { SidebarKeys.folder(groupKey, it) })
            }
        }
        is WorkspaceSelection.Sprite -> modules.firstNotNullOfOrNull { module ->
            module.resourceTrees[ResourceGroup.SPRITES]?.items?.firstOrNull { it.first == selection.path }?.let { (_, folder) ->
                val groupKey = SidebarKeys.resourceGroup(module.path, ResourceGroup.SPRITES)
                revealIn(module, SidebarKeys.itemRow(groupKey, selection.path), listOf(groupKey) + folderKeys(groupKey, folder))
            }
        }
        WorkspaceSelection.CustomEvents -> gameRow(SidebarFixedRow.CUSTOM_EVENTS)
        WorkspaceSelection.Cast -> gameRow(SidebarFixedRow.CAST)
        WorkspaceSelection.Story -> gameRow(SidebarFixedRow.STORY)
        WorkspaceSelection.GameMap -> gameRow(SidebarFixedRow.GAME_MAP)
    }
}

/**
 * Where the item [name] in [folder] of [group] is in the list of [module], which has no band over it.
 */
internal fun groupItemRevealOf(module: String, group: FolderGroup, name: String, folder: String): SidebarReveal {
    val groupKey = SidebarKeys.folderGroup(module, group)
    return SidebarReveal(SidebarKeys.itemRow(groupKey, name), folderKeys(groupKey, folder))
}

/**
 * The keys of [folder] of the tree [groupKey] and of every folder it is in, none for an empty one.
 */
private fun folderKeys(groupKey: String, folder: String): List<String> = generateSequence(folder) { FolderPaths.parentOf(it) }
    .takeWhile { it.isNotEmpty() }
    .map { SidebarKeys.folder(groupKey, it) }
    .toList()

private val TYPE_GROUPS = FolderGroup.entries.filter { it.kind != null }

/**
 * Shows the row of what the center shows ([reveal]) once whenever that changes, whoever changed it: what it is in is opened,
 * and the list scrolled no further than it takes. A folder closed afterwards stays closed. While the sidebar is filtered,
 * where nothing opens, only a row that matches is scrolled to, and the rest is done once the filter is cleared.
 *
 * @param reveal Null while nothing is shown, or what was left open isn't known yet.
 */
@Composable
internal fun RevealingSelection(
    reveal: SidebarReveal?,
    tree: SidebarTree,
    walk: SidebarWalk,
) {
    val revealed = remember { Ref<SidebarReveal>() }
    LaunchedEffect(reveal, tree.isFiltering) {
        if (revealed.value == reveal) return@LaunchedEffect
        if (!tree.isFiltering) {
            revealed.value = reveal
            reveal?.openedKeys?.forEach { key -> if (!tree.isExpanded(key)) tree.expand(key) }
        }
        walk.show(reveal?.rowKey)
    }
}
