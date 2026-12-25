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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.actors.FolderedKind
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypesController
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import com.pandulapeter.kubrikoCreator.screenplay.ScreenplayStore
import com.pandulapeter.kubrikoCreator.workspace.ProjectLayout
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import kotlinx.coroutines.flow.StateFlow

/**
 * What the sidebar's groups with folders show for the open project, from its folders.
 *
 * @param blockTypesController The project's block-built types, or null if it hasn't opted in to them.
 */
@Composable
internal fun rememberFolderTreeGroupsOf(
    blockTypesController: BlockTypesController?,
    layout: StateFlow<ProjectLayout>,
    screenplay: ScreenplayStore,
    types: List<BlockTypeDefinition>,
    selectedTypeName: String?,
    sceneNames: List<String>,
    openSceneName: String?,
    selection: WorkspaceSelection,
): Map<FolderGroup, FolderTreeGroupState> {
    val typeFolders = blockTypesController?.folders?.collectAsState()?.value.orEmpty()
    val sceneFolders = layout.collectAsState().value.sceneFolders
    val pages = pageGroupState(screenplay.current.collectAsState().value, screenplay.currentFolders.collectAsState().value, (selection as? WorkspaceSelection.Page)?.name)
    return rememberFolderTreeGroups(types.takeIf { blockTypesController != null }, typeFolders, selectedTypeName, sceneNames, sceneFolders, openSceneName, pages)
}

/**
 * What the sidebar's groups with folders show ([folderTreeGroups]), computed again only when one of these changes (of
 * [types], only what the sidebar shows of them, so typing into a Block doesn't).
 *
 * @param types The project's block-built types, or null if it hasn't opted in to them.
 */
@Composable
internal fun rememberFolderTreeGroups(
    types: List<BlockTypeDefinition>?,
    typeFolders: Map<FolderedKind, Set<String>>,
    selectedTypeName: String?,
    sceneNames: List<String>,
    sceneFolders: Set<String>,
    openSceneName: String?,
    pages: FolderTreeGroupState,
): Map<FolderGroup, FolderTreeGroupState> {
    val sidebarTypes = remember(types) { types?.map(SidebarType::of) }
    return remember(sidebarTypes, typeFolders, selectedTypeName, sceneNames, sceneFolders, openSceneName, pages) {
        folderTreeGroups(sidebarTypes, typeFolders, selectedTypeName, sceneNames, sceneFolders, openSceneName, pages)
    }
}

/**
 * What the sidebar's groups with folders show: the screenplay's pages, the type groups for projects that opted in to
 * them, and the Scenes.
 *
 * @param openSceneName The Scene open in the center, if any.
 * @param pages The pages with their folders and the one open in the center ([pageGroupState]).
 */
internal fun folderTreeGroups(
    types: List<SidebarType>?,
    typeFolders: Map<FolderedKind, Set<String>>,
    selectedTypeName: String?,
    sceneNames: List<String>,
    sceneFolders: Set<String>,
    openSceneName: String?,
    pages: FolderTreeGroupState = FolderTreeGroupState(emptyList(), emptySet(), null),
): Map<FolderGroup, FolderTreeGroupState> = buildMap {
    put(FolderGroup.PAGES, pages)
    if (types != null) {
        listOf(FolderGroup.ACTOR_TYPES, FolderGroup.MANAGER_TYPES).forEach { group -> put(group, typeGroupState(types.filter { it.kind == group.kind }, group.kind?.let(typeFolders::get).orEmpty(), selectedTypeName)) }
    }
    put(FolderGroup.SCENES, FolderTreeGroupState(sceneNames.map { it to FolderPaths.parentOf(it) }, sceneFolders, openSceneName))
}

private fun typeGroupState(types: List<SidebarType>, folders: Set<String>, selectedTypeName: String?) = FolderTreeGroupState(
    items = types.map { it.name to it.folder },
    folders = folders,
    selectedName = selectedTypeName,
    kotlinBlocks = types.mapNotNull { type -> type.kotlinBlock?.let { type.name to it } }.toMap(),
)

/**
 * What the Screenplay group shows: the pages [names], each in the folder its path names, the [folders], and the page
 * [openPage] open in the center.
 */
internal fun pageGroupState(names: List<String>, folders: Set<String>, openPage: String?) =
    FolderTreeGroupState(names.map { it to PageNaming.folderOf(it) }, folders, openPage)
