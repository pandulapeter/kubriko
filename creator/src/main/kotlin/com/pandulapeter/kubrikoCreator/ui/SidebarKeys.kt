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

import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.project.ResourceGroup

/**
 * The keys of what the sidebar's [SidebarOutline] holds, built from the module and group each is in, so that two modules'
 * folders of the same path, or the Kotlin files' packages and a group's folders, are never confused.
 */
internal object SidebarKeys {
    fun module(module: String) = "module:$module"

    /**
     * The Game group of the [module] holding the game.
     */
    fun game(module: String) = "$module|game"

    fun folderGroup(module: String, group: FolderGroup) = "$module|folders:${group.name}"

    fun resourceGroup(module: String, group: ResourceGroup) = "$module|files:${group.name}"

    /**
     * The tree [group]'s folders are shown in within [module]: sprites, sounds, and music are among the files' groups.
     */
    fun treeOf(module: String, group: FolderGroup) = ResourceGroup.entries.firstOrNull { it.folderGroup == group }?.let { resourceGroup(module, it) } ?: folderGroup(module, group)

    /**
     * Where the documents of [module] are listed, whose folder rows are [folder]s of it.
     */
    fun documents(module: String) = "$module|documents"

    /**
     * A folder of the group [groupKey]: its path, or the Kotlin tree's own key for its rows ([KotlinTreeRow.key]).
     */
    fun folder(groupKey: String, path: String) = "$groupKey|$path"

    /**
     * The row of the header of the group [groupKey], of those whose headers are never closed.
     */
    fun headerRow(groupKey: String) = "$groupKey-header"

    /**
     * The row of the folder at [path] in the tree [groupKey].
     */
    fun folderRow(groupKey: String, path: String) = "$groupKey-folder-$path"

    /**
     * The row of the item or document called [name] in the tree [groupKey].
     */
    fun itemRow(groupKey: String, name: String) = "$groupKey-item-$name"

    /**
     * The row of the shared custom Blocks in the tree [groupKey] of the Actor types.
     */
    fun sharedCustomBlocksRow(groupKey: String) = "$groupKey-project-blocks"
}
