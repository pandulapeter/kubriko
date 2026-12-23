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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.project.GameSettings
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.scenes.SceneStore
import com.pandulapeter.kubrikoCreator.workspace.ProjectLayout
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection

/**
 * What the center can lead to while nothing is open: the first Actor type, Manager type, and Scene of the project, null
 * where it has none, and new ones.
 *
 * @param newGroups The groups the project can make a new item in: a project without block-built types has none of theirs.
 * @param open Shows one of the project's things in the center.
 * @param startNew Starts naming a new item of the group in the sidebar, where every new one is named.
 */
@Immutable
internal class WorkspaceStart(
    val firstActorType: String? = null,
    val firstManagerType: String? = null,
    val firstScene: String? = null,
    val newGroups: Set<FolderGroup> = emptySet(),
    val open: (WorkspaceSelection) -> Unit = {},
    val startNew: (FolderGroup) -> Unit = {},
)

/**
 * What the open project's work can start from, where the workspace provides it.
 */
internal val LocalWorkspaceStart = compositionLocalOf { WorkspaceStart() }

/**
 * The [LocalWorkspaceStart] of a project of these [types], [resources], and [layout], the same instance while what it leads
 * to stays the same, however its types' Blocks change.
 *
 * @param settings The game's settings, which name its first Scene, or null while they aren't known.
 */
@Composable
internal fun rememberWorkspaceStart(
    types: List<BlockTypeDefinition>,
    resources: Map<ResourceGroup, List<ProjectResource>>,
    layout: ProjectLayout,
    settings: GameSettings?,
    selection: SelectionController,
    newItemRequest: NewItemRequest,
): WorkspaceStart {
    val sidebarTypes = remember(types) { types.map(SidebarType::of) }
    val sceneNames = remember(resources) { sceneNamesOf(resources) }
    return remember(sidebarTypes, sceneNames, settings?.firstScene, layout, selection, newItemRequest) {
        workspaceStartOf(
            types = sidebarTypes,
            sceneNames = sceneNames,
            gamesFirstScene = settings?.firstScene,
            newGroups = layout.newItemGroups,
            open = { selection.show(it) },
            startNew = newItemRequest::request,
        )
    }
}

/**
 * The [WorkspaceStart] of a project of these [types] and Scenes: the first of a kind is the one on top in the sidebar, and
 * the first Scene the one the game starts with ([gamesFirstScene]), if there is one of that name.
 */
internal fun workspaceStartOf(
    types: List<SidebarType>,
    sceneNames: List<String>,
    gamesFirstScene: String?,
    newGroups: Set<FolderGroup>,
    open: (WorkspaceSelection) -> Unit,
    startNew: (FolderGroup) -> Unit,
): WorkspaceStart {
    fun firstTypeOf(kind: BlockTypeKind) = firstInSidebar(types.filter { it.kind == kind }.map { it.name to it.folder })
    return WorkspaceStart(
        firstActorType = firstTypeOf(BlockTypeKind.ACTOR),
        firstManagerType = firstTypeOf(BlockTypeKind.MANAGER),
        firstScene = gamesFirstScene?.takeIf { it in sceneNames } ?: firstInSidebar(sceneNames.map { it to FolderPaths.parentOf(it) }),
        newGroups = newGroups,
        open = open,
        startNew = startNew,
    )
}

/**
 * The names of the project's Scenes among its [resources], sorted, one that several modules have once.
 */
internal fun sceneNamesOf(resources: Map<ResourceGroup, List<ProjectResource>>): List<String> =
    resources[ResourceGroup.SCENES].orEmpty().map { SceneStore.nameOf(it.file) }.distinct().sorted()

private fun firstInSidebar(items: List<Pair<String, String>>) =
    folderTreeRows(items, folders = emptySet(), collapsed = emptySet()).firstNotNullOfOrNull { (it as? FolderTreeRow.Item)?.name }
