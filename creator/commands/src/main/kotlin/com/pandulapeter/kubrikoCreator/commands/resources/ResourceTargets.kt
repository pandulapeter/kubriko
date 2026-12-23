/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.resources

import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.screenplay.projectPathOf
import com.pandulapeter.kubrikoCreator.project.VirtualFolderStore
import java.io.File

/**
 * The file of the resource at [path] (from `composeResources`) a change to it is about: the one the last scan found, or
 * where a new one goes.
 */
internal fun CommandContext.resourceTarget(path: String): CommandTarget.File {
    val file = spriteFiles()?.files?.get(path) ?: fontFiles()?.files?.get(path) ?: File(scenes.resourcesDirectory, path)
    return CommandTarget.File(projectPathOf(file))
}

/**
 * Every file that is, was, or could be a resource at one of [paths] (from `composeResources`): one per source set, whether
 * there is one or not, since a change that moves or deletes a resource is about where it was too, and its
 * entry in each sidebar folder any of them is in.
 */
internal fun CommandContext.resourceTargets(vararg paths: String): Set<CommandTarget> {
    val folders = paths.flatMapTo(LinkedHashSet()) { path -> virtualFoldersOf(ResourceKind.of(path))?.filesOf(ResourceKind.nameOf(path)).orEmpty().map { it.parentFile } }
    return paths.flatMapTo(LinkedHashSet()) { path ->
        composeResourcesDirectories().map { CommandTarget.File(projectPathOf(File(it, path))) } +
            folders.map { CommandTarget.File(projectPathOf(File(it, VirtualFolderStore.entryNameOf(ResourceKind.nameOf(path))))) }
    }
}

/**
 * The files holding what Kubriko Creator keeps about the sprite or font at [path], its sidebar folder and its sheet; none for
 * other resources.
 *
 * @param folders The sidebar folders the change is about, whether the resource is in them now or not.
 */
internal fun CommandContext.folderEntryTargets(path: String, folders: Collection<String> = emptyList()): Set<CommandTarget> {
    val store = virtualFoldersOf(ResourceKind.of(path)) ?: return emptySet()
    val name = ResourceKind.nameOf(path)
    return (store.filesOf(name) + folders.map { store.entryOf(name, it) }).mapTo(LinkedHashSet()) { CommandTarget.File(projectPathOf(it)) }
}
