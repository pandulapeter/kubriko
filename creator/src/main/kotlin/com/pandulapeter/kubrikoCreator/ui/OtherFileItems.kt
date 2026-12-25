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
 * ([canOpenOutside]), which is told instead. Every row offers a new file in its folder in its ⋮ and right-click menu, named in
 * place, and a file also Rename and Delete.
 */
internal fun SidebarListScope.otherFileItems(
    module: SidebarModule,
    rows: List<FolderTreeRow>,
    tree: SidebarTree,
    actions: FileActions,
    naming: SidebarNamingState,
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
            is FolderTreeRow.Folder -> Column(sidebarItemMotion()) {
                val key = SidebarKeys.folder(groupKey, row.path)
                SidebarFolderRow(
                    name = row.name,
                    depth = row.depth + module.depth,
                    isExpanded = row.isExpanded,
                    onToggle = { tree.toggle(key) },
                    actions = listOf(
                        newFileAction {
                            tree.expand(key)
                            naming.start(SidebarNaming.NewFile(module.path, row.path))
                        },
                    ),
                    subfolderActions = tree.subfolderActions(key),
                )
                NewFileField(module, row.path, row.depth + 1 + module.depth, actions, naming)
            }
            is FolderTreeRow.Item -> Column(sidebarItemMotion()) {
                val places = LocalPlaceOpening.current
                val systemOpening = LocalSystemOpening.current
                if (naming.current == SidebarNaming.RenamedFile(row.name)) {
                    RenamedFileField(row.name, row.depth + module.depth, rowKeyOf = { SidebarKeys.itemRow(groupKey, it) }, actions, naming)
                } else {
                    SidebarItem(
                        icon = if (isCode(row.name)) Res.drawable.ic_code else Res.drawable.ic_file,
                        accent = Accent.CODE,
                        text = FolderPaths.nameOf(row.name),
                        depth = row.depth + module.depth,
                        isSelected = row.name == selectedPath,
                        onClick = { if (!places.openCode(row.name)) files[row.name]?.file?.let { file -> if (canOpenOutside(Mention.of(row.name))) systemOpening.openFile(file) else systemOpening.tellUnopened(file.path) } },
                        actions = listOf(newFileAction { naming.start(SidebarNaming.NewFile(module.path, module.folderOf(row.name))) }) + fileChangeActions(row.name, actions, naming),
                    )
                }
            }
        }
    }
}
