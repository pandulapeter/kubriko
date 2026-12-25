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

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.ui.components.CompactTextField
import com.pandulapeter.kubrikoCreator.ui.components.MenuIconButton
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.components.clearedByEscape
import com.pandulapeter.kubrikoCreator.workspace.ProjectLayout
import com.pandulapeter.kubrikoCreator.workspace.SidebarFolderExpansion
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_new
import kubriko.creator.generated.resources.action_new_document
import kubriko.creator.generated.resources.action_new_sprite
import kubriko.creator.generated.resources.action_new_storyline
import kubriko.creator.generated.resources.action_sprite_from_frames
import kubriko.creator.generated.resources.choice_none_found
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_branch
import kubriko.creator.generated.resources.ic_edit
import kubriko.creator.generated.resources.ic_file
import kubriko.creator.generated.resources.ic_sprite
import kubriko.creator.generated.resources.sidebar_filter
import kubriko.creator.generated.resources.sidebar_filter_placeholder
import org.jetbrains.compose.resources.stringResource

/**
 * The project's contents: what belongs to the whole game ([gameSection]), its Actor types, Manager types, and Scenes as trees of folders, then its other files grouped
 * by what they are, and its documents by the folders they are in, below a field that narrows them all to those whose names match what is typed ([matchesSidebarFilter],
 * highlighted in them), opening the folders that hold them (Cmd/Ctrl+F focuses it, and Escape clears it). In a project of several Gradle modules, each module's are under a band of its own,
 * nested as the modules are ([sidebarModules]). Clicking a type edits it, and clicking a Scene opens it; clicking the selected one again, or empty
 * space, selects nothing. Opening a closed folder, group, or module shows the folders in it closed, and the buttons a
 * row holding folders shows while it is pointed at open or close every one of them.
 *
 * @param folderGroups The groups with folders it shows (the type groups only for projects that opted in to them).
 * @param layout Where the types and new Scenes are kept, which decides the modules they are shown in.
 * @param gameModule The folder of the module chosen as the game's in the toolbar, whose branch opens first in a project
 *   that isn't opted in.
 * @param dragState Where types, Scenes, pages, documents, and folders are dragged to: folders (bands too, for documents), and
 *   the open Scene.
 * @param documentActions What the documents listed in each band do ([documentRows]); a band offers New document too.
 * @param resourceActions What the sprites, sounds, and music do ([resourceGroupSection]); files of theirs dropped onto
 *   the sidebar are added.
 * @param selection What the center shows, whose row is scrolled to and what it is in opened ([RevealingSelection]): a document,
 *   a sprite, or what the Game group opens lights up its row.
 * @param virtualFolders The sprites' and fonts' folders, which are Kubriko Creator's own.
 * @param folderExpansion Where what is open is kept for the next session, if anywhere, and what it follows.
 * @param filter What the filter field holds and the request for it to take the focus (Cmd/Ctrl+F), which its caller
 *   keeps so that they outlive the composition.
 * @param findable What the filter finds inside the rows, listed under them only then.
 * @param newItemRequest Asks for a new item to be named here, as the New menu does.
 */
@Composable
internal fun ProjectSidebar(
    modifier: Modifier,
    resources: Map<ResourceGroup, List<ProjectResource>>,
    folderGroups: Map<FolderGroup, FolderTreeGroupState>,
    folderActions: FolderTreeActions,
    dragState: SidebarDragState,
    documentActions: DocumentActions,
    resourceActions: ResourceActions = ResourceActions(),
    selection: WorkspaceSelection = WorkspaceSelection.None,
    layout: ProjectLayout = ProjectLayout(),
    gameModule: String? = null,
    virtualFolders: VirtualFolderStates = VirtualFolderStates(),
    folderExpansion: SidebarFolderExpansion? = null,
    flashedName: String? = null,
    flashKey: Any? = null,
    filter: SidebarFilterState = remember { SidebarFilterState() },
    newItemRequest: NewItemRequest = remember { NewItemRequest() },
    findable: SidebarFindable = SidebarFindable(),
) = Column(
    modifier = modifier,
) {
    val query = filter.query
    val isFiltering = query.isNotBlank()
    val selectedSprite = (selection as? WorkspaceSelection.Sprite)?.path
    val modules = remember(resources, folderGroups, layout, gameModule, virtualFolders, selectedSprite) {
        sidebarModules(resources, folderGroups, layout, gameModule, virtualFolders).map { it.withSelectedSprite(selectedSprite) }
    }
    val isGrouped = modules.size > 1
    val structure = remember(modules) { modules.map { it.withoutSelection() } }
    val outline = remember(structure) { SidebarOutline(structure.flatMap { it.outlineNodes(isGrouped) }) }
    val expansion = rememberSidebarExpansion(folderExpansion, outline) { group -> modules.map { SidebarKeys.treeOf(it.path, group) } }
    val matchingFixedRows = rememberMatchingFixedRows(query)
    val shownModules = remember(query, modules, matchingFixedRows, findable) { if (isFiltering) filteredModules(modules, query, matchingFixedRows, findable) else modules }
    val tree = remember(outline, expansion, isFiltering) { SidebarTree(outline, expansion, isFiltering) }
    val listState = rememberLazyListState()
    val walk = rememberSidebarWalk(listState)
    val naming = walk.naming
    val previousRows = remember { arrayOfNulls<SidebarRows>(1) }
    val rows by remember(shownModules, isGrouped, tree) {
        derivedStateOf { SidebarRows.of(shownModules, isGrouped, tree, previousRows[0]).also { previousRows[0] = it } }
    }
    val currentFlash by rememberUpdatedState(SidebarFlash(flashedName, flashKey))
    val flash = remember { { currentFlash } }
    var revealedKey by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(revealedKey) {
        revealedKey?.let { listState.revealItem(it) }
        revealedKey = null
    }
    LaunchedEffect(shownModules, rows, naming.current) {
        // The list is built with its new rows only once this frame is laid out.
        withFrameNanos { }
        walk.settle()
    }
    val isRestored = expansion.keptChoices != null
    RevealingSelection(remember(selection, structure, isRestored) { if (isRestored) sidebarRevealOf(selection, structure, isGrouped) else null }, tree, walk)
    val startNew = { item: SidebarNewItem ->
        item.target(modules)?.let { target ->
            filter.query = ""
            // Not through the tree, which opens nothing while it is filtered, as it still is here.
            target.openedKeys.forEach(expansion::expand)
            naming.start(target.naming)
            revealedKey = target.revealKey
        }
        Unit
    }
    LaunchedEffect(newItemRequest.item) {
        newItemRequest.item?.let(startNew)
        newItemRequest.consume()
    }
    SidebarTopRow(
        query = query,
        onQueryChange = { filter.query = it },
        filterFocus = filter.focus,
        onWalked = walk::enterFromAbove,
        newItems = remember(modules) { sidebarNewItems(modules) },
        resourceActions = resourceActions,
        onNew = startNew,
    )
    CompositionLocalProvider(LocalSidebarFilter provides query, LocalSidebarWalk provides walk, LocalSidebarMoving provides remember(modules, dragState) { SidebarMoving(modules, dragState) }) {
        LazyColumn(
            modifier = Modifier.weight(1f).pointerInput(folderActions) { detectTapGestures { folderActions.onSelectionCleared() } }.fileDropTarget(::resourceFilesAmong, resourceActions.onAdd).walkedBy(walk, tree).scrolledWhileDraggedOver(listState, dragState),
            state = listState,
        ) {
            walk.onListBuilt(
                SidebarListScope(this, tree).apply {
                    // A first row that is always there, so the list keeps its top in place, not whatever row came first: module bands
                    // that appear once the project is read are inserted above that row, and would otherwise be scrolled out of view.
                    passedOver(key = "sidebar-top") { Spacer(Modifier.height(1.dp)) }
                    newProjectDocumentRow(naming, documentActions)
                    val openModules = HashSet<String>()
                    shownModules.forEach { module ->
                        if (module.parent != null && module.parent !in openModules) return@forEach
                        val bandKey = SidebarKeys.module(module.path).takeIf { isGrouped }
                        if (bandKey != null) moduleHeaderRow(module, tree, dragState, naming)
                        if (bandKey == null || tree.isExpanded(bandKey)) {
                            openModules += module.path
                            moduleSections(module, bandKey, selection, folderActions, resourceActions, dragState, tree, naming, rows, flash)
                            documentRows(
                                module = module,
                                bandKey = bandKey,
                                actions = documentActions,
                                dragState = dragState,
                                tree = tree,
                                naming = naming,
                                selectedDocument = (selection as? WorkspaceSelection.Document)?.path,
                                onSelectionCleared = folderActions.onSelectionCleared,
                                rows = rows,
                                flash = flash,
                            )
                        }
                    }
                    if (isFiltering && shownModules.isEmpty()) noneFoundRow()
                }.rows,
            )
        }
    }
}

/**
 * Scrolls the sidebar's list while something is held near its top or bottom edge, so that it can be dropped in a folder out
 * of view.
 */
@Composable
private fun Modifier.scrolledWhileDraggedOver(listState: LazyListState, dragState: SidebarDragState): Modifier {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    ScrollingAtEdges(listState, isDragging = dragState.dragged != null, maximumStep = 24.dp) { edge, maximumStep -> edgeScrollStep(bounds, dragState.pointer, edge, maximumStep) }
    return onGloballyPositioned { bounds = it.boundsInRoot() }
}

/**
 * The band of [module] in a project of several modules, which opens and closes what it holds and offers New document.
 */
private fun SidebarListScope.moduleHeaderRow(
    module: SidebarModule,
    tree: SidebarTree,
    dragState: SidebarDragState,
    naming: SidebarNamingState,
) {
    val moduleKey = SidebarKeys.module(module.path)
    row(key = moduleKey, parent = module.parent?.let(SidebarKeys::module), treeKey = moduleKey) {
        SidebarModuleHeader(
            modifier = sidebarItemMotion().folderDropTarget(dragState, SidebarDragState.FolderKey(group = null, path = module.path)),
            path = module.path,
            depth = module.depth,
            isExpanded = tree.isExpanded(moduleKey),
            onToggle = { tree.toggle(moduleKey) },
            subfolderActions = tree.subfolderActions(moduleKey),
            actions = listOf(
                newDocumentAction {
                    tree.expand(moduleKey)
                    naming.start(SidebarNaming.NewDocument(module.path, ""))
                },
            ),
        )
    }
}

/**
 * What the sidebar shows when nothing matches the filter.
 */
private fun SidebarListScope.noneFoundRow() = passedOver(key = "filter-none") {
    Text(
        modifier = sidebarItemMotion(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)),
        text = stringResource(Res.string.choice_none_found),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * The groups of one [module]: the Game group, those with folders, then its other files ([documentRows] follow them).
 */
private fun SidebarListScope.moduleSections(
    module: SidebarModule,
    bandKey: String?,
    selection: WorkspaceSelection,
    folderActions: FolderTreeActions,
    resourceActions: ResourceActions,
    dragState: SidebarDragState,
    tree: SidebarTree,
    naming: SidebarNamingState,
    rows: SidebarRows,
    flash: () -> SidebarFlash,
) {
    gameSection(module, bandKey, tree, selection, onSelected = folderActions.onFixedRowSelected)
    FolderGroup.entries.forEach { group ->
        folderTreeSection(
            module = module,
            group = group,
            bandKey = bandKey,
            actions = folderActions,
            dragState = dragState,
            tree = tree,
            naming = naming,
            rows = rows,
            flash = flash,
        )
    }
    module.resourceGroups.forEach { group ->
        resourceGroupSection(
            module = module,
            group = group,
            bandKey = bandKey,
            tree = tree,
            rows = rows,
            actions = resourceActions,
            folderActions = folderActions,
            dragState = dragState,
            naming = naming,
        )
    }
}

/**
 * The filter field, and the New menu after it, offering [newItems]: sprites, sounds, and music are asked for here (files
 * through [resourceActions], a new sprite's name in [NewSpriteDialog]), and the rest named in the sidebar ([onNew]).
 */
@Composable
private fun SidebarTopRow(
    query: String,
    onQueryChange: (String) -> Unit,
    filterFocus: FocusRequest,
    onWalked: () -> Unit,
    newItems: List<SidebarNewItem>,
    resourceActions: ResourceActions,
    onNew: (SidebarNewItem) -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    var isCreatingSprite by remember { mutableStateOf(false) }
    if (isCreatingSprite) NewSpriteDialog(onCreate = resourceActions.onCreateSprite, onDismiss = { isCreatingSprite = false })
    SidebarFilterField(
        modifier = Modifier.weight(1f),
        query = query,
        onQueryChange = onQueryChange,
        focus = filterFocus,
        onWalked = onWalked,
    )
    MenuIconButton(
        icon = Res.drawable.ic_add,
        label = Res.string.action_new,
        options = newItems,
        optionText = { item ->
            when (item) {
                is SidebarNewItem.GroupItem -> stringResource(item.group.newItemLabel)
                SidebarNewItem.Storyline -> stringResource(Res.string.action_new_storyline)
                is SidebarNewItem.Resource -> stringResource(item.kind.addLabel)
                SidebarNewItem.Sprite -> stringResource(Res.string.action_new_sprite)
                SidebarNewItem.SpriteFromFrames -> stringResource(Res.string.action_sprite_from_frames)
                SidebarNewItem.Document -> stringResource(Res.string.action_new_document)
            }
        },
        optionIcon = { item ->
            when (item) {
                is SidebarNewItem.GroupItem -> item.group.icon
                SidebarNewItem.Storyline -> Res.drawable.ic_branch
                is SidebarNewItem.Resource -> item.kind.icon
                SidebarNewItem.Sprite -> Res.drawable.ic_edit
                SidebarNewItem.SpriteFromFrames -> Res.drawable.ic_sprite
                SidebarNewItem.Document -> Res.drawable.ic_file
            }
        },
        onSelected = { item ->
            when (item) {
                is SidebarNewItem.Resource -> resourceActions.onChoose(item.kind)
                SidebarNewItem.Sprite -> isCreatingSprite = true
                SidebarNewItem.SpriteFromFrames -> resourceActions.onImportFrames()
                is SidebarNewItem.GroupItem, SidebarNewItem.Storyline, SidebarNewItem.Document -> onNew(item)
            }
        },
    )
}

@Composable
private fun SidebarFilterField(
    query: String,
    onQueryChange: (String) -> Unit,
    focus: FocusRequest,
    onWalked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focus.isPending) {
        if (focus.isPending) {
            focusRequester.requestFocus()
            focus.consume()
        }
    }
    WithTooltip(
        modifier = modifier,
        label = stringResource(Res.string.sidebar_filter),
        shortcut = AppAction.FILTER_SIDEBAR.shortcut?.label(),
    ) {
        SidebarFilterField(query, onQueryChange, Modifier.fillMaxWidth().focusRequester(focusRequester).leftByDown(onWalked))
    }
}

/**
 * Down in the filter field goes on to the list under it.
 */
private fun Modifier.leftByDown(onWalked: () -> Unit) = onPreviewKeyEvent { event ->
    (event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown).also { isLeft -> if (isLeft) onWalked() }
}

@Composable
private fun SidebarFilterField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier,
) = CompactTextField(
    modifier = modifier.clearedByEscape(query) { onQueryChange("") },
    value = query,
    onValueChange = onQueryChange,
    placeholder = stringResource(Res.string.sidebar_filter_placeholder),
    isClearable = true,
)
