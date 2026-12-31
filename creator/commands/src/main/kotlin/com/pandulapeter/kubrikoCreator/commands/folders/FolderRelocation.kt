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

import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.FollowedPlaces
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.following
import com.pandulapeter.kubrikoCreator.commands.resources.placesNamingResources
import com.pandulapeter.kubrikoCreator.commands.resources.resourceFilesOnDisk
import com.pandulapeter.kubrikoCreator.commands.scenes.followScenes
import com.pandulapeter.kubrikoCreator.commands.scenes.placesNamingScenes
import com.pandulapeter.kubrikoCreator.commands.screenplay.markdownFollowing
import com.pandulapeter.kubrikoCreator.commands.screenplay.projectPathOf
import com.pandulapeter.kubrikoCreator.commands.screenplay.validatePageName
import com.pandulapeter.kubrikoCreator.commands.screenplay.withMentionsFollowed
import com.pandulapeter.kubrikoCreator.commands.storylines.storylinesFollowing
import com.pandulapeter.kubrikoCreator.commands.storylines.withBeatPagesFollowed
import com.pandulapeter.kubrikoCreator.commands.thenRestoring
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import com.pandulapeter.kubrikoCreator.screenplay.PathMove
import kotlinx.coroutines.withContext

/**
 * Why the folder at [path] of [group], an existing one, can't be at [newPath] instead: as a new folder there, or because
 * a page or a folder in it would get a name past the limit.
 */
internal fun CommandContext.validateFolderRelocation(group: FolderGroup, path: String, newPath: String): Rejection? =
    validateNewFolder(group, newPath) ?: validateRelocatedPages(group, path, newPath)

private fun CommandContext.validateRelocatedPages(group: FolderGroup, path: String, newPath: String): Rejection? = if (group == FolderGroup.PAGES) {
    (itemsOf(FolderGroup.PAGES).filter { (_, folder) -> FolderPaths.isWithin(folder, path) }.map { (page, _) -> page } +
        foldersOf(FolderGroup.PAGES).filter { it != path && FolderPaths.isWithin(it, path) })
        .firstNotNullOfOrNull { page -> validatePageName(newPath + page.removePrefix(path))?.takeIf { it.reason == NameProblem.PAGE_NAME_TOO_LONG } }
} else {
    null
}

/**
 * Moves the folder at [path] of [group], with everything in it, to [newPath], as renaming and moving a folder both do: a
 * Scene's or audio file's name is its path, so what uses it follows, and so do the screenplay's mentions of everything in
 * it, and what shows the folder is told first ([FolderMoves]).
 *
 * @param isFollowed Whether what uses the folder's contents follows, rather than only the folder moving ([com.pandulapeter.kubrikoCreator.commands.WriteCommand.restore]).
 * @param movingBack What moves it back from [newPath].
 */
@EditorMutation
internal suspend fun CommandContext.relocateFolder(
    group: FolderGroup,
    path: String,
    newPath: String,
    isFollowed: Boolean,
    movingBack: Invocation<*>,
): Applied = if (isFollowed) {
    undoneByFollowing(following(path, newPath) { from, to -> placesNamingFolder(group, from, to) }) {
        if (group == FolderGroup.PAGES) {
            withBeatPagesFollowed(folderMove(group, path, newPath)) { relocate(group, path, newPath, isFollowed = true, movingBack) }
        } else {
            relocate(group, path, newPath, isFollowed = true, movingBack)
        }
    }
} else {
    relocate(group, path, newPath, isFollowed = false, movingBack)
}

/**
 * What names something in the folder [from] of [group], as it is once it names it in [to], where the folder is now.
 */
private suspend fun CommandContext.placesNamingFolder(group: FolderGroup, from: String, to: String): FollowedPlaces = when (group) {
    FolderGroup.PAGES -> folderMove(group, from, to).let { move -> FollowedPlaces(types = storylinesFollowing(move), markdown = withContext(ioDispatcher) { markdownFollowing(listOf(move)) }) }
    FolderGroup.ACTOR_TYPES, FolderGroup.MANAGER_TYPES -> FollowedPlaces(onDisk = { FollowedPlaces(markdown = markdownFollowing(listOf(folderMove(group, from, to)))) })
    FolderGroup.SCENES -> placesNamingScenes(
        withContext(ioDispatcher) { scenes.scanNames() }.filter { FolderPaths.isWithin(FolderPaths.parentOf(it), to) }.associateBy { from + it.removePrefix(to) },
    )
    FolderGroup.SPRITES, FolderGroup.FONTS, FolderGroup.CUSTOM_EVENTS -> FollowedPlaces()
    FolderGroup.SOUNDS, FolderGroup.MUSIC -> {
        val (renames, moves) = withContext(ioDispatcher) {
            audioFilesMovedWith(resourceFilesOnDisk().map { it.path }.distinct(), to, from) to audioFolderMoves(to, from)
        }
        placesNamingResources(renames.entries.associate { (path, oldPath) -> oldPath to path }, moves.map { it.reversed() })
    }
}

/**
 * How the folder at [path] of [group], pages or types, moves to [newPath].
 */
private fun folderMove(group: FolderGroup, path: String, newPath: String): PathMove = if (group == FolderGroup.PAGES) {
    PathMove("${PageNaming.FOLDER}/$path", "${PageNaming.FOLDER}/$newPath")
} else {
    checkNotNull(group.kind).let { kind -> PathMove(DefinitionPaths.folderPath(kind, path), DefinitionPaths.folderPath(kind, newPath)) }
}

@EditorMutation
private suspend fun CommandContext.relocate(
    group: FolderGroup,
    path: String,
    newPath: String,
    isFollowed: Boolean,
    movingBack: Invocation<*>,
): Applied {
    if (isFollowed) rejectionOfFolderOnDisk(group, newPath)?.let { return Applied.failed(it) }
    val sceneNames = if (group == FolderGroup.SCENES) withContext(ioDispatcher) { scenes.scanNames() } else null
    val sceneFiles = sceneNames?.let { sceneFilesWithin(it, path) }.orEmpty()
    val sceneRenames = sceneFiles.keys.associateWith { newPath + it.removePrefix(path) }
    val (audioMoves, audioRenames) = if (group.isAudio && isFollowed) {
        withContext(ioDispatcher) {
            audioFolderMoves(path, newPath) to audioFilesMovedWith(resourceFilesOnDisk().map { it.path }.distinct(), path, newPath)
        }
    } else {
        emptyList<PathMove>() to emptyMap()
    }
    folderMoves.onMoving(FolderMove(group, path, newPath))
    moveFolder(group, path, newPath, sceneRenames)?.let { rejection -> return Applied(inverse = null, failure = rejection) }
    if (!isFollowed) return Applied(inverse = movingBack)
    val restoring = followAudioFiles(audioRenames) + followScenes(sceneRenames)
    val moves = when (group) {
        FolderGroup.PAGES, FolderGroup.ACTOR_TYPES, FolderGroup.MANAGER_TYPES -> listOf(folderMove(group, path, newPath))
        FolderGroup.SCENES -> withContext(ioDispatcher) {
            sceneFiles.map { (scene, file) -> PathMove(file, projectPathOf(scenes.fileOf(sceneRenames.getValue(scene)))) }
        }
        FolderGroup.SPRITES, FolderGroup.FONTS, FolderGroup.CUSTOM_EVENTS -> emptyList()
        FolderGroup.SOUNDS, FolderGroup.MUSIC -> audioMoves
    }
    return withMentionsFollowed(moves, Applied(inverse = movingBack.thenRestoring(restoring)))
}

/**
 * The file of every Scene of [sceneNames] in [folder], by the Scene's name: a folder of Scenes may be in more than one module.
 */
private suspend fun CommandContext.sceneFilesWithin(sceneNames: List<String>, folder: String) = withContext(ioDispatcher) {
    sceneNames.filter { FolderPaths.isWithin(FolderPaths.parentOf(it), folder) }.associateWith { projectPathOf(scenes.fileOf(it)) }
}
