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

import com.pandulapeter.kubrikoCreator.ui.components.Accent
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.ic_code
import kubriko.creator.generated.resources.ic_folder_open
import org.jetbrains.compose.resources.stringResource

/**
 * The [rows] of the Kotlin files of the group [groupKey] ([kotlinTreeRows]), [indent] levels further in: platform
 * containers and package folders, opened and closed in [tree] by a click, and the files, which a click opens in the code
 * editor, the one at [selectedPath] being shown there.
 */
internal fun SidebarListScope.kotlinTreeItems(
    groupKey: String,
    rows: List<KotlinTreeRow>,
    indent: Int,
    tree: SidebarTree,
    selectedPath: String?,
) = treeRows(
    items = rows,
    parent = groupKey,
    key = { row -> SidebarKeys.folder(groupKey, row.key) },
    depthOf = { it.depth },
    treeKeyOf = { row -> if (row is KotlinTreeRow.File) null else SidebarKeys.folder(groupKey, row.key) },
) { row ->
    val key = SidebarKeys.folder(groupKey, row.key)
    when (row) {
        is KotlinTreeRow.Container -> SidebarFolderRow(
            modifier = sidebarItemMotion(),
            name = row.platform?.let { stringResource(it.title) } ?: row.sourceSet.orEmpty(),
            depth = row.depth + indent,
            isExpanded = row.isExpanded,
            icon = row.platform?.icon ?: Res.drawable.ic_folder_open,
            onToggle = { tree.toggle(key) },
            subfolderActions = tree.subfolderActions(key),
        )
        is KotlinTreeRow.Package -> SidebarFolderRow(
            modifier = sidebarItemMotion(),
            name = row.name,
            depth = row.depth + indent,
            isExpanded = row.isExpanded,
            onToggle = { tree.toggle(key) },
            subfolderActions = tree.subfolderActions(key),
        )
        is KotlinTreeRow.File -> SidebarItem(
            modifier = sidebarItemMotion(),
            icon = Res.drawable.ic_code,
            accent = Accent.CODE,
            text = row.resource.name,
            detail = row.detail,
            depth = row.depth + indent,
            isSelected = row.resource.relativePath == selectedPath,
            onClick = LocalPlaceOpening.current.let { places -> { places.openCode(row.resource.relativePath) } },
        )
    }
}
