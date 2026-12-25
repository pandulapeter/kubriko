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

import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.ic_branch
import kubriko.creator.generated.resources.ic_cast
import kubriko.creator.generated.resources.ic_conversation
import kubriko.creator.generated.resources.ic_custom_block
import kubriko.creator.generated.resources.ic_list
import kubriko.creator.generated.resources.ic_map
import kubriko.creator.generated.resources.ic_send
import kubriko.creator.generated.resources.sidebar_game
import org.jetbrains.compose.resources.stringResource

/**
 * The Game group of [module], first in the module holding the game: the rows of what belongs to the whole game rather than
 * to one kind of type ([SidebarModule.gameRows]), under a header that opens and closes them but offers no folders, since
 * the rows are always the same but for what the filter finds in them ([SidebarModule.found]). Left out when the module has none of them, or the filter finds none.
 *
 * @param bandKey The key of the row of [module]'s band, or null in a project of one module.
 * @param selection What the center shows, which lights up its row.
 */
internal fun SidebarListScope.gameSection(
    module: SidebarModule,
    bandKey: String?,
    tree: SidebarTree,
    selection: WorkspaceSelection,
    onSelected: (SidebarFixedRow) -> Unit,
) {
    if (module.gameRows.isEmpty()) return
    val groupKey = SidebarKeys.game(module.path)
    val isExpanded = tree.isExpanded(groupKey)
    row(key = groupKey, parent = bandKey, treeKey = groupKey) {
        SidebarClosableHeader(
            modifier = sidebarItemMotion(),
            icon = Res.drawable.ic_list,
            title = stringResource(Res.string.sidebar_game),
            accent = Accent.EVENT,
            indent = module.depth,
            isExpanded = isExpanded,
            onToggle = { tree.toggle(groupKey) },
        )
    }
    if (isExpanded) {
        module.gameRows.forEach { fixedRow ->
            val rowKey = SidebarKeys.itemRow(groupKey, fixedRow.name)
            row(key = rowKey, parent = groupKey) {
                SidebarItem(
                    modifier = sidebarItemMotion(),
                    icon = fixedRow.icon,
                    text = stringResource(fixedRow.title),
                    onClick = { onSelected(fixedRow) },
                    isSelected = fixedRow.isShownBy(selection),
                    depth = module.depth,
                    accent = Accent.EVENT,
                )
            }
            module.found.inRows[fixedRow].orEmpty().forEach { item ->
                row(key = item.rowKey(rowKey), parent = rowKey) { SidebarFoundRow(item, fixedRow.icon, Accent.EVENT, depth = module.depth + 1) }
            }
        }
    }
}

private val SidebarFixedRow.icon
    get() = when (this) {
        SidebarFixedRow.GAME_MAP -> Res.drawable.ic_map
        SidebarFixedRow.SHARED_CUSTOM_BLOCKS -> Res.drawable.ic_custom_block
        SidebarFixedRow.CUSTOM_EVENTS -> Res.drawable.ic_send
        SidebarFixedRow.CAST -> Res.drawable.ic_cast
        SidebarFixedRow.CONVERSATIONS -> Res.drawable.ic_conversation
        SidebarFixedRow.STORY -> Res.drawable.ic_branch
    }

private fun SidebarFixedRow.isShownBy(selection: WorkspaceSelection) = when (this) {
    SidebarFixedRow.GAME_MAP -> selection == WorkspaceSelection.GameMap
    SidebarFixedRow.SHARED_CUSTOM_BLOCKS -> selection == WorkspaceSelection.BlockType(ProjectCustomBlocks.TYPE_NAME)
    SidebarFixedRow.CUSTOM_EVENTS -> selection == WorkspaceSelection.CustomEvents
    SidebarFixedRow.CAST -> selection == WorkspaceSelection.Cast
    SidebarFixedRow.CONVERSATIONS -> selection == WorkspaceSelection.BlockType(Conversations.TYPE_NAME)
    SidebarFixedRow.STORY -> selection == WorkspaceSelection.Story
}
