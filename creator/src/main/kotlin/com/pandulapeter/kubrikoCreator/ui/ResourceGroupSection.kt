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
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add_font
import kubriko.creator.generated.resources.action_add_music
import kubriko.creator.generated.resources.action_add_sound
import kubriko.creator.generated.resources.action_add_sprite
import kubriko.creator.generated.resources.action_new_folder
import kubriko.creator.generated.resources.action_paste
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_code
import kubriko.creator.generated.resources.ic_create_new_folder
import kubriko.creator.generated.resources.ic_file
import kubriko.creator.generated.resources.ic_font
import kubriko.creator.generated.resources.ic_music
import kubriko.creator.generated.resources.ic_paste
import kubriko.creator.generated.resources.ic_scene
import kubriko.creator.generated.resources.ic_sound
import kubriko.creator.generated.resources.ic_sprite
import org.jetbrains.compose.resources.stringResource

/**
 * The header of a group of [module]'s files that aren't types or Scenes, then, while it is open in [tree], its files as
 * a tree: the Kotlin files by package, and the sprites, sounds, and music by their folders ([resourceTreeItems]). A group
 * with none is only its header, faded, which says where such files go without a line of its own for each. In the module
 * new resources go to (the one making Scenes), the sprites', sounds', and music's header offers adding and pasting more
 * and a new folder, and takes a file dropped on it out of its folder, and each of their files offers Rename (typed in
 * place) and Delete, in its ⋮ and right-click menu; another module's are another `Res`, which the game's commands never
 * change.
 *
 * @param bandKey The key of the row of [module]'s band, or null in a project of one module.
 * @param rows The trees' rows ([SidebarRows]), worked out outside the list's builder.
 * @param folderActions What the sprites', sounds', and music's folders and files do.
 * @param fileActions What the Kotlin files and the others without a list of their own do, any module's.
 * @param naming What is being named in the sidebar.
 * @param selectedCode The path of the file the code editor shows, if it is shown.
 */
internal fun SidebarListScope.resourceGroupSection(
    module: SidebarModule,
    group: ResourceGroup,
    bandKey: String?,
    tree: SidebarTree,
    rows: SidebarRows,
    actions: ResourceActions,
    fileActions: FileActions,
    folderActions: FolderTreeActions,
    dragState: SidebarDragState,
    naming: SidebarNamingState,
    selectedCode: String?,
) {
    val groupKey = SidebarKeys.resourceGroup(module.path, group)
    val isExpanded = tree.isExpanded(groupKey)
    val groupResources = module.resources[group].orEmpty()
    val kind = group.resourceKind?.takeIf { FolderGroup.SCENES in module.creatingGroups }
    val resourceTree = module.resourceTrees[group]
    val folderGroup = group.folderGroup?.takeIf { resourceTree != null }
    val isEmpty = groupResources.isEmpty() && resourceTree?.hasShownFolders != true
    row(key = groupKey, parent = bandKey, treeKey = groupKey.takeUnless { isEmpty }) {
        SidebarClosableHeader(
            modifier = sidebarItemMotion().then(
                if (kind != null && folderGroup != null) Modifier.folderDropTarget(dragState, SidebarDragState.FolderKey(folderGroup, resourceTree?.root.orEmpty(), module.path)) else Modifier,
            ),
            icon = group.icon,
            title = stringResource(group.title),
            accent = Accent.CODE,
            indent = module.depth,
            isExpanded = isExpanded,
            isEmpty = isEmpty,
            onToggle = { tree.toggle(groupKey) },
            subfolderActions = tree.subfolderActions(groupKey),
            actions = when (group) {
                ResourceGroup.KOTLIN, ResourceGroup.OTHER -> newFileActions(module, group, tree, naming)
                else -> kind?.let {
                    resourceGroupActions(it, actions) + listOfNotNull(
                        folderGroup?.let { folders ->
                            ContextAction(stringResource(Res.string.action_new_folder), Res.drawable.ic_create_new_folder) {
                                tree.expand(groupKey)
                                naming.start(SidebarNaming.NewFolder(folders, resourceTree?.root.orEmpty()))
                            }
                        },
                    )
                }.orEmpty()
            },
        )
    }
    when {
        !isExpanded || (isEmpty && naming.current !is SidebarNaming.NewFolder) -> Unit
        resourceTree != null -> resourceTreeItems(
            module = module,
            group = group,
            indent = module.depth,
            isChangeable = kind != null,
            actions = folderActions,
            dragState = dragState,
            tree = tree,
            rows = rows,
            naming = naming,
        )
        group == ResourceGroup.KOTLIN -> {
            newKotlinFileRow(module, fileActions, naming)
            kotlinTreeItems(
                module = module,
                rows = rows.kotlinOf(module, tree),
                tree = tree,
                actions = fileActions,
                naming = naming,
                selectedPath = selectedCode,
            )
        }
        group == ResourceGroup.OTHER -> {
            newFileRow(module, fileActions, naming)
            otherFileItems(
                module = module,
                rows = rows.otherFilesOf(module, tree),
                tree = tree,
                actions = fileActions,
                naming = naming,
                selectedPath = selectedCode,
            )
        }
        else -> Unit
    }
}

/**
 * What the header of the group of [kind]'s files offers: choosing more of them, and pasting them.
 */
@Composable
private fun resourceGroupActions(kind: ResourceKind, actions: ResourceActions) = listOf(
    ContextAction(stringResource(kind.addLabel), Res.drawable.ic_add) { actions.onChoose(kind) },
    ContextAction(stringResource(Res.string.action_paste), Res.drawable.ic_paste, onClick = actions.onPaste),
)

/**
 * What the header of the Kotlin files, or of the others without a list of their own, of [module] offers: a new one beside the
 * topmost, unless there is no Kotlin file to tell where one goes.
 */
@Composable
private fun newFileActions(module: SidebarModule, group: ResourceGroup, tree: SidebarTree, naming: SidebarNamingState): List<ContextAction> {
    val groupKey = SidebarKeys.resourceGroup(module.path, group)
    val files = module.resources[group].orEmpty()
    if (files.isEmpty()) return emptyList()
    val start = { started: SidebarNaming ->
        tree.expand(groupKey)
        naming.start(started)
    }
    return listOf(
        if (group == ResourceGroup.KOTLIN) {
            newKotlinFileAction { kotlinPlaceOf(folderKey = null, files, module.kotlinRootPackage)?.let { start(SidebarNaming.NewKotlinFile(module.path, folderKey = null, it)) } }
        } else {
            newFileAction { start(SidebarNaming.NewFile(module.path, "")) }
        },
    )
}

internal val ResourceKind.icon
    get() = when (this) {
        ResourceKind.SPRITE -> Res.drawable.ic_sprite
        ResourceKind.FONT -> Res.drawable.ic_font
        ResourceKind.SOUND -> Res.drawable.ic_sound
        ResourceKind.MUSIC -> Res.drawable.ic_music
    }

/**
 * The label of the action choosing files of this kind to add.
 */
internal val ResourceKind.addLabel
    get() = when (this) {
        ResourceKind.SPRITE -> Res.string.action_add_sprite
        ResourceKind.FONT -> Res.string.action_add_font
        ResourceKind.SOUND -> Res.string.action_add_sound
        ResourceKind.MUSIC -> Res.string.action_add_music
    }

private val ResourceGroup.icon
    get() = when (this) {
        ResourceGroup.SCENES -> Res.drawable.ic_scene
        ResourceGroup.DOCUMENTS -> Res.drawable.ic_file
        ResourceGroup.SPRITES -> Res.drawable.ic_sprite
        ResourceGroup.FONTS -> Res.drawable.ic_font
        ResourceGroup.SOUNDS -> Res.drawable.ic_sound
        ResourceGroup.MUSIC -> Res.drawable.ic_music
        ResourceGroup.KOTLIN -> Res.drawable.ic_code
        ResourceGroup.OTHER -> Res.drawable.ic_file
    }

/**
 * The resource groups the sidebar lists below the groups with folders (so not Scenes, nor documents, which are listed by
 * their folders): Kotlin files always, and every other kind only when the project has some.
 */
internal fun shownResourceGroups(resources: Map<ResourceGroup, List<ProjectResource>>) = ResourceGroup.entries.filter { group ->
    group != ResourceGroup.SCENES && group != ResourceGroup.DOCUMENTS && (group == ResourceGroup.KOTLIN || resources[group].orEmpty().isNotEmpty())
}
