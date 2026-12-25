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

import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.screenplay.Mention
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.LocalSystemOpening
import com.pandulapeter.kubrikoCreator.ui.screenplay.canOpenOutside
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.ic_code
import kubriko.creator.generated.resources.ic_file

/**
 * The [rows] of the files of [module] that are in no other group, by their folders. A click opens a text in the code editor,
 * the one at [selectedPath] being shown there, and anything else in the system's app for it, unless the system may run it
 * ([canOpenOutside]), which is told instead.
 */
internal fun SidebarListScope.otherFileItems(
    module: SidebarModule,
    rows: List<FolderTreeRow>,
    tree: SidebarTree,
    selectedPath: String?,
) {
    val groupKey = SidebarKeys.resourceGroup(module.path, ResourceGroup.OTHER)
    val files = module.resources[ResourceGroup.OTHER].orEmpty().associateBy { it.relativePath }
    treeRows(
        items = rows,
        parent = groupKey,
        key = { it.rowKey(groupKey) },
        depthOf = { it.depth },
        treeKeyOf = { row -> (row as? FolderTreeRow.Folder)?.let { SidebarKeys.folder(groupKey, it.path) } },
    ) { row ->
        when (row) {
            is FolderTreeRow.Folder -> {
                val key = SidebarKeys.folder(groupKey, row.path)
                SidebarFolderRow(
                    modifier = sidebarItemMotion(),
                    name = row.name,
                    depth = row.depth + module.depth,
                    isExpanded = row.isExpanded,
                    onToggle = { tree.toggle(key) },
                    subfolderActions = tree.subfolderActions(key),
                )
            }
            is FolderTreeRow.Item -> {
                val places = LocalPlaceOpening.current
                val systemOpening = LocalSystemOpening.current
                SidebarItem(
                    modifier = sidebarItemMotion(),
                    icon = if (isCode(row.name)) Res.drawable.ic_code else Res.drawable.ic_file,
                    accent = Accent.CODE,
                    text = FolderPaths.nameOf(row.name),
                    depth = row.depth + module.depth,
                    isSelected = row.name == selectedPath,
                    onClick = { if (!places.openCode(row.name)) files[row.name]?.file?.let { file -> if (canOpenOutside(Mention.of(row.name))) systemOpening.openFile(file) else systemOpening.tellUnopened(file.path) } },
                )
            }
        }
    }
}
