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
import com.pandulapeter.kubrikoCreator.actors.CustomBlockIcon
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.ui.actorTypes.accent
import com.pandulapeter.kubrikoCreator.ui.actorTypes.drawable
import com.pandulapeter.kubrikoCreator.ui.actorTypes.icon
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.story.newStorylineRow
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add_font
import kubriko.creator.generated.resources.action_add_music
import kubriko.creator.generated.resources.action_add_sound
import kubriko.creator.generated.resources.action_add_sprite
import kubriko.creator.generated.resources.action_delete_actor_type
import kubriko.creator.generated.resources.action_delete_custom_event
import kubriko.creator.generated.resources.action_delete_manager_type
import kubriko.creator.generated.resources.action_delete_page
import kubriko.creator.generated.resources.action_delete_resource
import kubriko.creator.generated.resources.action_delete_scene
import kubriko.creator.generated.resources.action_find_usages
import kubriko.creator.generated.resources.action_new_actor_type
import kubriko.creator.generated.resources.action_new_custom_event
import kubriko.creator.generated.resources.action_new_manager_type
import kubriko.creator.generated.resources.action_new_page
import kubriko.creator.generated.resources.action_new_scene
import kubriko.creator.generated.resources.action_new_shared_custom_block
import kubriko.creator.generated.resources.custom_event_name_placeholder
import kubriko.creator.generated.resources.custom_events
import kubriko.creator.generated.resources.duplicate_has_kotlin_block
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_branch
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.ic_duplicate
import kubriko.creator.generated.resources.ic_font
import kubriko.creator.generated.resources.ic_music
import kubriko.creator.generated.resources.ic_page
import kubriko.creator.generated.resources.ic_scene
import kubriko.creator.generated.resources.ic_search
import kubriko.creator.generated.resources.ic_send
import kubriko.creator.generated.resources.ic_sound
import kubriko.creator.generated.resources.ic_sprite
import kubriko.creator.generated.resources.new_actor_type_hint
import kubriko.creator.generated.resources.new_manager_type_hint
import kubriko.creator.generated.resources.new_page_hint
import kubriko.creator.generated.resources.new_resource_hint
import kubriko.creator.generated.resources.new_scene_hint
import kubriko.creator.generated.resources.resource_group_actor_types
import kubriko.creator.generated.resources.resource_group_fonts
import kubriko.creator.generated.resources.resource_group_manager_types
import kubriko.creator.generated.resources.resource_group_music
import kubriko.creator.generated.resources.resource_group_scenes
import kubriko.creator.generated.resources.resource_group_screenplay
import kubriko.creator.generated.resources.resource_group_sounds
import kubriko.creator.generated.resources.resource_group_sprites
import org.jetbrains.compose.resources.stringResource
/**
 * What a sidebar group with folders shows.
 *
 * @param items The names of its types or Scenes, each with the folder it is in (empty for none).
 * @param folders Every folder of the group, empty ones too.
 * @param selectedName The item shown in the center, if it is one of these.
 * @param root The folder holding everything shown, which isn't shown itself ([trimmedTo]): `sounds` while every sound
 *   is in it, so the Sounds group doesn't open on a folder of that name; empty for none.
 * @param kotlinBlocks A custom Block written in Kotlin of each type that has one ([SidebarType.kotlinBlock]).
 * @param descriptions What each item is, said under its name, of those anybody described where they are listed with it.
 */
internal data class FolderTreeGroupState(
    val items: List<Pair<String, String>>,
    val folders: Set<String>,
    val selectedName: String? = null,
    val root: String = "",
    val kotlinBlocks: Map<String, String> = emptyMap(),
    val descriptions: Map<String, String> = emptyMap(),
)

/**
 * What the sidebar's groups with folders do. The ones that return a [Rejection] say why a name can't be used, or null.
 *
 * @param onDuplicate Copies an item, giving the copy's name once there is one. It isn't offered when null.
 */
internal class FolderTreeActions(
    val onSelected: (FolderGroup, name: String) -> Unit,
    val onSelectionCleared: () -> Unit,
    val onCreateItem: (FolderGroup, name: String) -> Rejection?,
    val onCreateFolder: (FolderGroup, path: String) -> Rejection?,
    val onRenameFolder: (FolderGroup, path: String, newName: String) -> Rejection?,
    val onDeleteFolder: (FolderGroup, path: String, isEmpty: Boolean) -> Unit,
    val onRenameItem: (FolderGroup, name: String, newName: String) -> Rejection?,
    val onDeleteItem: (FolderGroup, name: String) -> Unit,
    val onFindUsages: (FolderGroup, name: String) -> Unit = { _, _ -> },
    val onNewSharedCustomBlock: () -> Unit = {},
    val onFixedRowSelected: (SidebarFixedRow) -> Unit = {},
    val onDuplicate: ((FolderGroup, name: String, onCreated: (copyName: String) -> Unit) -> Unit)? = null,
)

/**
 * A name being typed in the sidebar: in a group, a new item, a new storyline (among the Manager types), a new folder (in
 * [NewFolder.parent], empty for none), or a new name for a folder or an item; among the documents, a new one (in the
 * folder of [NewDocument.module] at [NewDocument.folder], empty for the module's own; [NewProjectDocument] at the top of
 * the sidebar, in the project's own) or a new name for one.
 */
internal sealed interface SidebarNaming {

    data class NewItem(val group: FolderGroup) : SidebarNaming

    data object NewStoryline : SidebarNaming

    data class NewFolder(val group: FolderGroup, val parent: String) : SidebarNaming

    data class RenamedFolder(val group: FolderGroup, val path: String) : SidebarNaming

    data class RenamedItem(val group: FolderGroup, val name: String) : SidebarNaming

    data class NewDocument(val module: String, val folder: String) : SidebarNaming

    data class RenamedDocument(val path: String) : SidebarNaming

    data object NewProjectDocument : SidebarNaming

    /**
     * A Kotlin file of [module] in [place], typed below the row [folderKey] ([KotlinTreeRow.key]) of its tree, or right below the
     * group's header for null.
     */
    data class NewKotlinFile(val module: String, val folderKey: String?, val place: KotlinPlace) : SidebarNaming

    /**
     * A file of [module] that is neither Kotlin nor in a list of its own, in [folder] below the module's.
     */
    data class NewFile(val module: String, val folder: String) : SidebarNaming

    /**
     * The Kotlin or other file at [path], from the project's root.
     */
    data class RenamedFile(val path: String) : SidebarNaming
}

/**
 * The header of a [group] of [module] and its tree of folders and items, indented by how many modules [module] is in. Every row offers what can be done to it the same
 * two ways: a ⋮ button that shows while it is pointed at, and its right-click menu, and a row holding folders has buttons
 * that open or close every one of them. What is being named appears where it will be, as a field that looks like its row.
 * An item dragged onto a folder, or onto any row, moves into that row's folder (onto the header or an item outside every
 * folder, out of them all), and an Actor type dragged into the open Scene is placed there. Only in the groups the module
 * is creating in ([SidebarModule.creatingGroups]) are items and folders added, and their folders renamed and deleted.
 *
 * @param bandKey The key of the row of [module]'s band, or null in a project of one module.
 * @param tree Which folders are open, by their [SidebarKeys].
 * @param naming What is being named in the sidebar.
 * @param rows The rows of every group ([SidebarRows]), worked out outside the list's builder.
 * @param flash What the AI just changed, read by the rows.
 */
internal fun SidebarListScope.folderTreeSection(
    module: SidebarModule,
    group: FolderGroup,
    bandKey: String?,
    actions: FolderTreeActions,
    dragState: SidebarDragState,
    tree: SidebarTree,
    naming: SidebarNamingState,
    rows: SidebarRows,
    flash: () -> SidebarFlash,
) {
    val state = module.folderGroups[group] ?: return
    val isCreating = group in module.creatingGroups
    val indent = module.depth
    val groupKey = SidebarKeys.folderGroup(module.path, group)
    val headerKey = SidebarKeys.headerRow(groupKey)
    row(key = headerKey, parent = bandKey) {
        SidebarGroupHeader(
            modifier = sidebarItemMotion(),
            group = group,
            module = module.path,
            indent = indent,
            isCreating = isCreating,
            isEmpty = state.items.isEmpty() && state.folders.isEmpty(),
            dragState = dragState,
            onNewItem = { naming.start(SidebarNaming.NewItem(group)) },
            onNewFolder = { naming.start(SidebarNaming.NewFolder(group, "")) },
            subfolderActions = tree.subfolderActions(groupKey),
        )
    }
    if (group == FolderGroup.ACTOR_TYPES && SidebarFixedRow.SHARED_CUSTOM_BLOCKS in module.fixedRows) {
        sharedCustomBlocksRow(groupKey, headerKey, indent, isSelected = state.selectedName == ProjectCustomBlocks.TYPE_NAME, actions)
        val rowKey = SidebarKeys.sharedCustomBlocksRow(groupKey)
        module.found.inRows[SidebarFixedRow.SHARED_CUSTOM_BLOCKS].orEmpty().forEach { item ->
            row(key = item.rowKey(rowKey), parent = rowKey) { SidebarFoundRow(item, CustomBlockIcon.BLOCK.drawable, Accent.EVENT, depth = indent + 1) }
        }
    }
    folderTreeItems(module, group, headerKey, actions, dragState, tree, naming, rows, flash)
}

/**
 * The tree of [group]'s folders and items in [module] without its header, as [folderTreeSection] shows it.
 *
 * @param headerKey The key of the row the tree is under, or null when its header is no row of the list.
 */
internal fun SidebarListScope.folderTreeItems(
    module: SidebarModule,
    group: FolderGroup,
    headerKey: String?,
    actions: FolderTreeActions,
    dragState: SidebarDragState,
    tree: SidebarTree,
    naming: SidebarNamingState,
    rows: SidebarRows,
    flash: () -> SidebarFlash,
) {
    val state = module.folderGroups[group] ?: return
    val isCreating = group in module.creatingGroups
    val indent = module.depth
    val groupKey = SidebarKeys.folderGroup(module.path, group)
    if (isCreating && naming.current == SidebarNaming.NewItem(group)) {
        passedOver(key = newItemKey(groupKey)) {
            SidebarNameField(
                modifier = sidebarItemMotion(),
                group = group,
                isFolder = false,
                depth = indent,
                rowKeyOf = { name -> SidebarKeys.itemRow(groupKey, name) },
                onName = { name -> actions.onCreateItem(group, name) },
                naming = naming,
            )
        }
    }
    if (isCreating && group == FolderGroup.MANAGER_TYPES && naming.current == SidebarNaming.NewStoryline) newStorylineRow(groupKey, indent, naming)
    if (isCreating && naming.current == SidebarNaming.NewFolder(group, "")) {
        passedOver(key = newFolderKey(groupKey)) {
            SidebarNameField(
                modifier = sidebarItemMotion(),
                group = group,
                isFolder = true,
                depth = indent,
                rowKeyOf = { name -> SidebarKeys.folderRow(groupKey, name) },
                onName = { name -> actions.onCreateFolder(group, name) },
                naming = naming,
            )
        }
    }
    val groupRows = rows.groupOf(module, group, tree) ?: return
    val folderOfItem = groupRows.folderOfItem
    treeRows(
        items = groupRows.rows.withFound(if (group.kind == null) emptyMap() else module.found.inTypes),
        parent = headerKey,
        key = { it.rowKey(groupKey) },
        depthOf = { it.depth },
        treeKeyOf = { (it.row as? FolderTreeRow.Folder)?.let { folder -> SidebarKeys.folder(groupKey, folder.path) } },
    ) { rowOrFound ->
        if (rowOrFound.found != null) {
            SidebarFoundRow(rowOrFound.found, Res.drawable.ic_branch, group.accent, depth = rowOrFound.depth + indent)
            return@treeRows
        }
        when (val row = rowOrFound.row) {
            is FolderTreeRow.Folder -> FolderTreeFolder(
                modifier = sidebarItemMotion(),
                module = module.path,
                group = group,
                groupKey = groupKey,
                row = row,
                indent = indent,
                isCreating = isCreating,
                actions = actions,
                dragState = dragState,
                tree = tree,
                naming = naming,
            )
            is FolderTreeRow.Item -> FolderTreeItem(
                modifier = sidebarItemMotion(),
                module = module.path,
                group = group,
                groupKey = groupKey,
                row = row,
                indent = indent,
                folder = folderOfItem[row.name].orEmpty(),
                isSelected = row.name == state.selectedName,
                isRenaming = naming.current == SidebarNaming.RenamedItem(group, row.name),
                isCreating = isCreating,
                kotlinBlock = state.kotlinBlocks[row.name],
                description = state.descriptions[row.name],
                actions = actions,
                dragState = dragState,
                naming = naming,
                flashKey = flash().keyFor(row.name),
            )
        }
    }
}

/**
 * An item of [group]'s tree in [module], in [folder], [indent] levels further in, or the field renaming it while
 * [isRenaming]. What can be created in the group ([isCreating]) can be duplicated, unless it has a [kotlinBlock]. Its
 * [description] is said under its name, if it has one.
 */
@Composable
private fun FolderTreeItem(
    module: String,
    group: FolderGroup,
    groupKey: String,
    row: FolderTreeRow.Item,
    indent: Int,
    folder: String,
    isSelected: Boolean,
    isRenaming: Boolean,
    isCreating: Boolean,
    kotlinBlock: String?,
    description: String?,
    actions: FolderTreeActions,
    dragState: SidebarDragState,
    naming: SidebarNamingState,
    flashKey: Any?,
    modifier: Modifier = Modifier,
) = if (isRenaming) {
    SidebarNameField(
        modifier = modifier,
        group = group,
        isFolder = false,
        depth = row.depth + indent,
        initialName = FolderPaths.nameOf(row.name),
        rowKeyOf = { name -> SidebarKeys.itemRow(groupKey, if (group.folderedKind != null) name else FolderPaths.child(FolderPaths.parentOf(row.name), name)) },
        onName = { name -> actions.onRenameItem(group, row.name, name) },
        naming = naming,
    )
} else {
    val moved = SidebarDragState.Dragged(row.name, group, folder, module)
    SidebarItem(
        moved = moved,
        modifier = modifier
            .itemDropTarget(dragState, SidebarDragState.FolderKey(group, folder, module), id = Triple(module, group, row.name))
            .sidebarDragSource(dragState, moved),
        icon = group.icon,
        accent = group.accent,
        text = FolderPaths.nameOf(row.name),
        description = description,
        depth = row.depth + indent,
        isSelected = isSelected,
        onClick = {
            when {
                dragState.isClickAfterDrag -> Unit
                isSelected -> actions.onSelectionCleared()
                else -> actions.onSelected(group, row.name)
            }
        },
        flashKey = flashKey,
        hints = LocalHealthHints.current.ofRow(group, row.name),
        actions = listOfNotNull(
            ContextAction(stringResource(Res.string.action_find_usages), Res.drawable.ic_search) { actions.onFindUsages(group, row.name) },
            renameAction { naming.start(SidebarNaming.RenamedItem(group, row.name)) },
            actions.onDuplicate?.takeIf { isCreating && group.hasCopies }?.let { onDuplicate ->
                duplicateAction(kotlinBlock) { onDuplicate(group, row.name) { copyName -> naming.start(SidebarNaming.RenamedItem(group, copyName)) } }
            },
            ListShortcut.REMOVE.action(Res.drawable.ic_delete, group.deleteItemLabel, isDestructive = true) { actions.onDeleteItem(group, row.name) },
        ),
    )
}

@Composable
private fun duplicateAction(kotlinBlock: String?, onDuplicate: () -> Unit) = ListShortcut.DUPLICATE.action(
    icon = Res.drawable.ic_duplicate,
    description = kotlinBlock?.let { stringResource(Res.string.duplicate_has_kotlin_block, it) },
    isEnabled = kotlinBlock == null,
    onClick = onDuplicate,
)

private val FolderGroup.hasCopies get() = kind != null || this == FolderGroup.SCENES

internal val FolderGroup.icon
    get() = when (this) {
        FolderGroup.ACTOR_TYPES, FolderGroup.MANAGER_TYPES -> checkNotNull(kind).icon
        FolderGroup.SCENES -> Res.drawable.ic_scene
        FolderGroup.PAGES -> Res.drawable.ic_page
        FolderGroup.SPRITES -> Res.drawable.ic_sprite
        FolderGroup.FONTS -> Res.drawable.ic_font
        FolderGroup.SOUNDS -> Res.drawable.ic_sound
        FolderGroup.MUSIC -> Res.drawable.ic_music
        FolderGroup.CUSTOM_EVENTS -> Res.drawable.ic_send
    }

internal val FolderGroup.accent
    get() = when (this) {
        FolderGroup.ACTOR_TYPES, FolderGroup.MANAGER_TYPES -> checkNotNull(kind).accent
        FolderGroup.SCENES -> Accent.SCENE
        FolderGroup.PAGES -> Accent.SCREENPLAY
        FolderGroup.SPRITES, FolderGroup.FONTS, FolderGroup.SOUNDS, FolderGroup.MUSIC -> Accent.CODE
        FolderGroup.CUSTOM_EVENTS -> Accent.EVENT
    }

internal val FolderGroup.title
    get() = when (this) {
        FolderGroup.ACTOR_TYPES -> Res.string.resource_group_actor_types
        FolderGroup.MANAGER_TYPES -> Res.string.resource_group_manager_types
        FolderGroup.SCENES -> Res.string.resource_group_scenes
        FolderGroup.PAGES -> Res.string.resource_group_screenplay
        FolderGroup.SPRITES -> Res.string.resource_group_sprites
        FolderGroup.FONTS -> Res.string.resource_group_fonts
        FolderGroup.SOUNDS -> Res.string.resource_group_sounds
        FolderGroup.MUSIC -> Res.string.resource_group_music
        FolderGroup.CUSTOM_EVENTS -> Res.string.custom_events
    }

internal val FolderGroup.newItemLabel
    get() = when (this) {
        FolderGroup.ACTOR_TYPES -> Res.string.action_new_actor_type
        FolderGroup.MANAGER_TYPES -> Res.string.action_new_manager_type
        FolderGroup.SCENES -> Res.string.action_new_scene
        FolderGroup.PAGES -> Res.string.action_new_page
        FolderGroup.SPRITES -> Res.string.action_add_sprite
        FolderGroup.FONTS -> Res.string.action_add_font
        FolderGroup.SOUNDS -> Res.string.action_add_sound
        FolderGroup.MUSIC -> Res.string.action_add_music
        FolderGroup.CUSTOM_EVENTS -> Res.string.action_new_custom_event
    }

internal val FolderGroup.deleteItemLabel
    get() = when (this) {
        FolderGroup.ACTOR_TYPES -> Res.string.action_delete_actor_type
        FolderGroup.MANAGER_TYPES -> Res.string.action_delete_manager_type
        FolderGroup.SCENES -> Res.string.action_delete_scene
        FolderGroup.PAGES -> Res.string.action_delete_page
        FolderGroup.SPRITES, FolderGroup.FONTS, FolderGroup.SOUNDS, FolderGroup.MUSIC -> Res.string.action_delete_resource
        FolderGroup.CUSTOM_EVENTS -> Res.string.action_delete_custom_event
    }

internal val FolderGroup.newItemHint
    get() = when (this) {
        FolderGroup.ACTOR_TYPES -> Res.string.new_actor_type_hint
        FolderGroup.MANAGER_TYPES -> Res.string.new_manager_type_hint
        FolderGroup.SCENES -> Res.string.new_scene_hint
        FolderGroup.PAGES -> Res.string.new_page_hint
        FolderGroup.SPRITES, FolderGroup.FONTS, FolderGroup.SOUNDS, FolderGroup.MUSIC -> Res.string.new_resource_hint
        FolderGroup.CUSTOM_EVENTS -> Res.string.custom_event_name_placeholder
    }

/**
 * The row of the project's own custom Blocks, under the Actor types, which call them.
 */
private fun SidebarListScope.sharedCustomBlocksRow(
    groupKey: String,
    headerKey: String,
    indent: Int,
    isSelected: Boolean,
    actions: FolderTreeActions,
) = row(key = SidebarKeys.sharedCustomBlocksRow(groupKey), parent = headerKey) {
    SidebarItem(
        modifier = sidebarItemMotion(),
        icon = CustomBlockIcon.BLOCK.drawable,
        text = stringResource(SidebarFixedRow.SHARED_CUSTOM_BLOCKS.title),
        onClick = { actions.onFixedRowSelected(SidebarFixedRow.SHARED_CUSTOM_BLOCKS) },
        isSelected = isSelected,
        depth = indent,
        accent = Accent.EVENT,
        actions = listOf(ContextAction(stringResource(Res.string.action_new_shared_custom_block), Res.drawable.ic_add, onClick = actions.onNewSharedCustomBlock)),
    )
}
