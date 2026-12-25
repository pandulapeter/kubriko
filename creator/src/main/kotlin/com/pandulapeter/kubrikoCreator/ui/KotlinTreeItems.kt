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
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.ic_code
import kubriko.creator.generated.resources.ic_folder_open
import org.jetbrains.compose.resources.stringResource

/**
 * The [rows] of the Kotlin files of [module] ([kotlinTreeRows]): platform containers and package folders, opened and closed in
 * [tree] by a click, and the files, which a click opens in the code editor, the one at [selectedPath] being shown there. Every
 * one offers a new Kotlin file in its package in its ⋮ and right-click menu, named in place, and a file also Rename and Delete.
 */
internal fun SidebarListScope.kotlinTreeItems(
    module: SidebarModule,
    rows: List<KotlinTreeRow>,
    tree: SidebarTree,
    actions: FileActions,
    naming: SidebarNamingState,
    selectedPath: String?,
) {
    val groupKey = SidebarKeys.resourceGroup(module.path, ResourceGroup.KOTLIN)
    val files = module.resources[ResourceGroup.KOTLIN].orEmpty()
    val startNew = { folderKey: String?, beside: ProjectResource? ->
        (beside?.let(::kotlinPlaceBeside) ?: kotlinPlaceOf(folderKey, files, module.kotlinRootPackage))?.let { place ->
            folderKey?.let { tree.expand(SidebarKeys.folder(groupKey, it)) }
            naming.start(SidebarNaming.NewKotlinFile(module.path, folderKey, place))
        }
        Unit
    }
    treeRows(
        items = rows,
        parent = groupKey,
        key = { row -> SidebarKeys.folder(groupKey, row.key) },
        depthOf = { it.depth },
        treeKeyOf = { row -> if (row is KotlinTreeRow.File) null else SidebarKeys.folder(groupKey, row.key) },
    ) { row ->
        val key = SidebarKeys.folder(groupKey, row.key)
        val depth = row.depth + module.depth
        Column(sidebarItemMotion()) {
            when (row) {
                is KotlinTreeRow.Container -> SidebarFolderRow(
                    name = row.platform?.let { stringResource(it.title) } ?: row.sourceSet.orEmpty(),
                    depth = depth,
                    isExpanded = row.isExpanded,
                    icon = row.platform?.icon ?: Res.drawable.ic_folder_open,
                    onToggle = { tree.toggle(key) },
                    actions = listOf(newKotlinFileAction { startNew(row.key, null) }),
                    subfolderActions = tree.subfolderActions(key),
                )
                is KotlinTreeRow.Package -> SidebarFolderRow(
                    name = row.name,
                    depth = depth,
                    isExpanded = row.isExpanded,
                    onToggle = { tree.toggle(key) },
                    actions = listOf(newKotlinFileAction { startNew(row.key, null) }),
                    subfolderActions = tree.subfolderActions(key),
                )
                is KotlinTreeRow.File -> if (naming.current == SidebarNaming.RenamedFile(row.key)) {
                    RenamedFileField(row.key, depth, rowKeyOf = { SidebarKeys.folder(groupKey, it) }, actions, naming)
                } else {
                    SidebarItem(
                        icon = Res.drawable.ic_code,
                        accent = Accent.CODE,
                        text = row.resource.name,
                        detail = row.detail,
                        depth = depth,
                        isSelected = row.key == selectedPath,
                        onClick = LocalPlaceOpening.current.let { places -> { places.openCode(row.key) } },
                        actions = listOf(newKotlinFileAction { startNew(kotlinFolderKeysOf(row.key, files, module.kotlinRootPackage).firstOrNull(), row.resource) }) + fileChangeActions(row.key, actions, naming),
                    )
                }
            }
            if (row !is KotlinTreeRow.File) NewKotlinFileField(module, row.key, depth + 1, actions, naming)
        }
    }
}
