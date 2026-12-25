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
import com.pandulapeter.kubrikoCreator.code.FileNaming
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_delete_resource
import kubriko.creator.generated.resources.action_new_file
import kubriko.creator.generated.resources.action_new_kotlin_file
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_code
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.ic_file
import kubriko.creator.generated.resources.new_file_hint
import kubriko.creator.generated.resources.new_kotlin_file_hint
import org.jetbrains.compose.resources.stringResource

/**
 * What the sidebar's Kotlin files and the others without a list of their own do. The ones that return a [Rejection] say why a
 * name can't be used, or null.
 */
internal class FileActions(
    val onCreateKotlin: (place: KotlinPlace, name: String) -> Rejection? = { _, _ -> null },
    val onCreate: (folder: String, name: String) -> Rejection? = { _, _ -> null },
    val onRename: (path: String, newName: String) -> Rejection? = { _, _ -> null },
    val onDelete: (path: String) -> Unit = {},
)

/**
 * The field naming a new Kotlin file of [module] right below its group's header, while [naming] says so.
 */
internal fun SidebarListScope.newKotlinFileRow(module: SidebarModule, actions: FileActions, naming: SidebarNamingState) {
    if ((naming.current as? SidebarNaming.NewKotlinFile)?.takeIf { it.module == module.path && it.folderKey == null } == null) return
    passedOver(key = newItemKey(SidebarKeys.resourceGroup(module.path, ResourceGroup.KOTLIN))) { NewKotlinFileField(module, folderKey = null, depth = module.depth, actions, naming) }
}

/**
 * The field naming a new file of [module], neither Kotlin nor of a list of its own, right below its group's header, while
 * [naming] says so.
 */
internal fun SidebarListScope.newFileRow(module: SidebarModule, actions: FileActions, naming: SidebarNamingState) {
    if (naming.current != SidebarNaming.NewFile(module.path, "")) return
    passedOver(key = newItemKey(SidebarKeys.resourceGroup(module.path, ResourceGroup.OTHER))) { NewFileField(module, folder = "", depth = module.depth, actions, naming) }
}

/**
 * The field naming a new Kotlin file below the row [folderKey] of [module]'s tree, shown while [naming] says so.
 */
@Composable
internal fun NewKotlinFileField(module: SidebarModule, folderKey: String?, depth: Int, actions: FileActions, naming: SidebarNamingState) {
    val current = (naming.current as? SidebarNaming.NewKotlinFile)?.takeIf { it.module == module.path && it.folderKey == folderKey } ?: return
    SidebarFileNameField(
        depth = depth,
        isTopLevel = false,
        placeholder = Res.string.new_kotlin_file_hint,
        icon = Res.drawable.ic_code,
        rowKeyOf = { name -> SidebarKeys.folder(SidebarKeys.resourceGroup(module.path, ResourceGroup.KOTLIN), FileNaming.kotlinPathOf(current.place.folder, name)) },
        onName = { name -> actions.onCreateKotlin(current.place, name) },
        naming = naming,
    )
}

/**
 * The field naming a new file in [folder] below [module]'s, shown while [naming] says so.
 */
@Composable
internal fun NewFileField(module: SidebarModule, folder: String, depth: Int, actions: FileActions, naming: SidebarNamingState) {
    if (naming.current != SidebarNaming.NewFile(module.path, folder)) return
    val path = module.documentFolderPath(folder)
    SidebarFileNameField(
        depth = depth,
        isTopLevel = false,
        placeholder = Res.string.new_file_hint,
        rowKeyOf = { name -> SidebarKeys.itemRow(SidebarKeys.resourceGroup(module.path, ResourceGroup.OTHER), FileNaming.pathOf(path, name)) },
        onName = { name -> actions.onCreate(path, name) },
        naming = naming,
    )
}

/**
 * The field renaming the file at [path], shown in place of its row, whose key [rowKeyOf] tells by the file's path.
 */
@Composable
internal fun RenamedFileField(path: String, depth: Int, rowKeyOf: (path: String) -> String, actions: FileActions, naming: SidebarNamingState) = SidebarFileNameField(
    depth = depth,
    isTopLevel = false,
    initialName = path.substringAfterLast('/'),
    icon = if (isCode(path)) Res.drawable.ic_code else Res.drawable.ic_file,
    rowKeyOf = { name -> rowKeyOf(FileNaming.renamedPathOf(path, name)) },
    onName = { name -> actions.onRename(path, name) },
    naming = naming,
)

/**
 * What the row of the file at [path] offers besides what makes another beside it.
 */
@Composable
internal fun fileChangeActions(path: String, actions: FileActions, naming: SidebarNamingState): List<ContextAction> = listOf(
    renameAction { naming.start(SidebarNaming.RenamedFile(path)) },
    ListShortcut.REMOVE.action(Res.drawable.ic_delete, Res.string.action_delete_resource, isDestructive = true) { actions.onDelete(path) },
)

@Composable
internal fun newKotlinFileAction(onClick: () -> Unit) = ContextAction(stringResource(Res.string.action_new_kotlin_file), Res.drawable.ic_add, onClick = onClick)

@Composable
internal fun newFileAction(onClick: () -> Unit) = ContextAction(stringResource(Res.string.action_new_file), Res.drawable.ic_add, onClick = onClick)
