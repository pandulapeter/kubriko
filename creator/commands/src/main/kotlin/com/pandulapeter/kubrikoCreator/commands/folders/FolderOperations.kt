/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.folders

import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.scenes.moveScenes
import com.pandulapeter.kubrikoCreator.commands.scenes.sceneNotMoved
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.moveWithoutReplacing
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import kotlinx.coroutines.withContext
import java.io.File

@EditorMutation
internal suspend fun CommandContext.createFolder(group: FolderGroup, path: String) {
    when (group) {
        FolderGroup.SCENES -> withContext(ioDispatcher) { scenes.createFolder(path) }
        FolderGroup.PAGES -> withContext(ioDispatcher) { screenplay.createFolder(path) }
        FolderGroup.ACTOR_TYPES, FolderGroup.MANAGER_TYPES, FolderGroup.CUSTOM_EVENTS -> requireBlockTypes.createFolder(checkNotNull(group.folderedKind), path)
        FolderGroup.SPRITES, FolderGroup.FONTS -> withContext(ioDispatcher) { virtualFoldersOf(group).createFolder(path) }
        FolderGroup.SOUNDS, FolderGroup.MUSIC -> withContext(ioDispatcher) { createAudioFolder(path) }
    }
}

@EditorMutation
internal suspend fun CommandContext.deleteFolder(group: FolderGroup, path: String) {
    when (group) {
        FolderGroup.SCENES -> withContext(ioDispatcher) { scenes.deleteFolder(path) }
        FolderGroup.PAGES -> withContext(ioDispatcher) { screenplay.deleteFolder(path) }
        FolderGroup.ACTOR_TYPES, FolderGroup.MANAGER_TYPES, FolderGroup.CUSTOM_EVENTS -> requireBlockTypes.deleteFolder(checkNotNull(group.folderedKind), path)
        FolderGroup.SPRITES, FolderGroup.FONTS -> withContext(ioDispatcher) { virtualFoldersOf(group).deleteFolder(path) }
        FolderGroup.SOUNDS, FolderGroup.MUSIC -> withContext(ioDispatcher) { deleteAudioFolder(path) }
    }
}

/**
 * Moves the folder at [path] of [group], and everything in it, to [newPath]. It stops at the first Scene, page, or file
 * that can't be moved, moving back the ones moved before it, so that nothing changes.
 *
 * @param sceneRenames The new name of each Scene in it, when [group] is the Scenes'.
 * @return Why it couldn't be moved (the Scene or page that couldn't), or null if everything was.
 */
@EditorMutation
internal suspend fun CommandContext.moveFolder(group: FolderGroup, path: String, newPath: String, sceneRenames: Map<String, String>): Rejection? {
    if (group.hasVirtualFolders) {
        return if (withContext(ioDispatcher) { virtualFoldersOf(group).moveFolder(path, newPath) }) null else Rejection(CommandProblem.RESOURCE_FOLDER_NOT_MOVED, path)
    }
    if (group.isAudio) {
        withContext(ioDispatcher) { moveAudioFolder(path, newPath) }?.let { return it }
        deleteFolder(group, path)
        return null
    }
    fun moved(oldPath: String) = newPath + oldPath.removePrefix(path)
    refreshFolders(group)
    foldersOf(group).filter { FolderPaths.isWithin(it, path) }.forEach { createFolder(group, moved(it)) }
    when (group) {
        FolderGroup.SCENES -> {
            moveScenes(sceneRenames)?.let { scene ->
                deleteFolder(group, newPath)
                return sceneNotMoved(scene)
            }
        }
        FolderGroup.PAGES -> withContext(ioDispatcher) {
            val movedPages = ArrayList<String>()
            screenplay.scanNames().filter { FolderPaths.isWithin(PageNaming.folderOf(it), path) }.forEach { page ->
                if (!screenplay.move(page, moved(page))) {
                    movedPages.asReversed().forEach { screenplay.move(moved(it), it) }
                    screenplay.deleteFolder(newPath)
                    return@withContext Rejection(CommandProblem.PAGE_NOT_MOVED, page)
                }
                movedPages += page
            }
            moveFilesLeft(File(project.rootDirectory, "${PageNaming.FOLDER}/$path"), File(project.rootDirectory, "${PageNaming.FOLDER}/$newPath"))
            null
        }?.let { return it }
        FolderGroup.ACTOR_TYPES, FolderGroup.MANAGER_TYPES -> requireBlockTypes.types.value
            .filter { it.kind == group.kind && FolderPaths.isWithin(it.folder, path) }
            .forEach { requireBlockTypes.put(it.withFolder(moved(it.folder))) }
        FolderGroup.CUSTOM_EVENTS -> requireBlockTypes.replaceDefinitions(
            DefinitionKinds.CUSTOM_EVENTS,
            put = model.customEvents.filter { FolderPaths.isWithin(it.folder, path) }.map { it.copy(folder = moved(it.folder)) },
        )
        FolderGroup.SPRITES, FolderGroup.FONTS, FolderGroup.SOUNDS, FolderGroup.MUSIC -> Unit
    }
    deleteFolder(group, path)
    return null
}

/**
 * Moves the files still in [from] (a page folder's images, once its pages moved) to the same places in [to]; one that
 * can't be moved stays, and so does the folder holding it.
 */
@EditorMutation
private fun CommandContext.moveFilesLeft(from: File, to: File) {
    if (!from.isDirectory) return
    ProjectTree.walk(from).filter { it.isFile }.toList().forEach { file ->
        val target = File(to, file.relativeTo(from).path)
        target.parentFile?.mkdirs()
        if (!target.exists() && file.moveWithoutReplacing(target)) {
            scenes.ownWrites.record(file)
            scenes.ownWrites.record(target)
        }
    }
}
