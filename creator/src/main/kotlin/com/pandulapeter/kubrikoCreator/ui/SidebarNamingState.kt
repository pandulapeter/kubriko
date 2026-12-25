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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.Ref
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup

/**
 * What is being named in the sidebar, if anything.
 *
 * @param onFinished Told when a naming is over, with the key of the row of what was named, or null when it named nothing.
 */
@Stable
internal class SidebarNamingState(
    private val onFinished: (rowKey: String?) -> Unit = {},
) {
    var current: SidebarNaming? by mutableStateOf(null)
        private set

    fun start(naming: SidebarNaming) {
        current = naming
    }

    fun finish(rowKey: String?) {
        current = null
        onFinished(rowKey)
    }
}

/**
 * Ends the [naming] whose row was among [modules] once it no longer is, as when the item being renamed is deleted by an AI or
 * an undo, since no field is left to end it. One that isn't listed yet, as a copy just made, is waited for.
 */
@Composable
internal fun EndingLostNaming(naming: SidebarNamingState, modules: List<SidebarModule>) {
    val wasListed = remember(naming.current) { Ref<Boolean>() }
    LaunchedEffect(naming.current, modules) {
        val current = naming.current ?: return@LaunchedEffect
        if (current.isListedIn(modules)) {
            wasListed.value = true
        } else if (wasListed.value == true) {
            naming.finish(null)
        }
    }
}

/**
 * Whether what this names, or the folder it names something new in, is in [modules].
 */
internal fun SidebarNaming.isListedIn(modules: List<SidebarModule>): Boolean = when (this) {
    is SidebarNaming.RenamedItem -> modules.any { module -> module.statesOf(group).any { state -> state.items.any { it.first == name } } }
    is SidebarNaming.RenamedFolder -> modules.any { it.hasFolder(group, path) }
    is SidebarNaming.NewFolder -> parent.isEmpty() || modules.any { it.hasFolder(group, parent) }
    is SidebarNaming.RenamedDocument -> modules.any { path in it.documents }
    is SidebarNaming.RenamedFile -> modules.any { module -> module.resources.values.any { files -> files.any { it.relativePath == path } } }
    is SidebarNaming.NewItem, SidebarNaming.NewStoryline, is SidebarNaming.NewDocument, SidebarNaming.NewProjectDocument,
    is SidebarNaming.NewKotlinFile, is SidebarNaming.NewFile,
    -> true
}

private fun SidebarModule.statesOf(group: FolderGroup): List<FolderTreeGroupState> =
    listOfNotNull(folderGroups[group]) + resourceTrees.filterKeys { it.folderGroup == group }.values

private fun SidebarModule.hasFolder(group: FolderGroup, path: String): Boolean = statesOf(group).any { state ->
    path in state.folders || state.items.any { (_, folder) -> FolderPaths.isWithin(folder, path) }
}
