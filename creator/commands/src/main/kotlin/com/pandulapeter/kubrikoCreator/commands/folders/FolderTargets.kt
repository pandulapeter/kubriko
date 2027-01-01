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
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.resources.resourceFilesOnDisk
import com.pandulapeter.kubrikoCreator.commands.resources.resourceTargets
import com.pandulapeter.kubrikoCreator.commands.scenes.sceneTargets
import com.pandulapeter.kubrikoCreator.commands.screenplay.projectPathOf
import com.pandulapeter.kubrikoCreator.commands.targetOfPath
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.project.FontFolderStore
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import com.pandulapeter.kubrikoCreator.sprites.SpriteFolderStore
import java.io.File

/**
 * The folder at [path] of [group] itself, as its path from the project's root.
 */
internal fun CommandContext.folderTarget(group: FolderGroup, path: String): CommandTarget.File = CommandTarget.File(
    when (group) {
        FolderGroup.ACTOR_TYPES, FolderGroup.MANAGER_TYPES, FolderGroup.CUSTOM_EVENTS -> DefinitionPaths.folderPath(checkNotNull(group.folderedKind), path)
        FolderGroup.SCENES -> projectPathOf(File(scenes.resourcesDirectory, "${FILES}scenes/$path"))
        FolderGroup.PAGES -> "${PageNaming.FOLDER}/$path"
        FolderGroup.SPRITES -> "${SpriteFolderStore.DIRECTORY}/$path"
        FolderGroup.FONTS -> "${FontFolderStore.DIRECTORY}/$path"
        FolderGroup.SOUNDS, FolderGroup.MUSIC -> projectPathOf(File(scenes.resourcesDirectory, "$FILES$path"))
    },
)

/**
 * The folder at [path] of [group] and everything in it, and, when the folder moves to [newPath], or did, everything as it is
 * called there and as it was called before. Blocks: a folder of pages, sprites, or fonts moves with every file in it, a page's
 * images and what is left of a deleted sprite too, and the last scan doesn't know where a change that was just made put the
 * sounds and music.
 */
internal fun CommandContext.folderTargets(group: FolderGroup, path: String, newPath: String = path): Set<CommandTarget> {
    val places = listOf(path, newPath).distinct()
    val targets = places.mapTo(LinkedHashSet<CommandTarget>()) { folderTarget(group, it) }
    places.forEach { place ->
        fun namesOf(name: String) = places.map { it + name.removePrefix(place) }
        contentsOf(RelationSubject.Folder(group, place)).forEach { subject ->
            when (subject) {
                is RelationSubject.Type -> targets += CommandTarget.BlockType(subject.name)
                is RelationSubject.Scene -> targets += sceneTargets(*namesOf(subject.name).toTypedArray())
                is RelationSubject.Page -> namesOf(subject.name).mapTo(targets, CommandTarget::Page)
                is RelationSubject.CustomEvent -> targets += CommandTarget.CustomEvent(subject.name)
                is RelationSubject.Resource -> Unit
                else -> inNoFolder(subject)
            }
        }
    }
    if (group == FolderGroup.PAGES || group.hasVirtualFolders) {
        val folders = places.map { folderTarget(group, it).path }
        folders.map { File(project.rootDirectory, it) }.forEach { folder ->
            folder.walkTopDown().filter { it.isFile && !ProjectTree.isSystemFile(it.name) }.map { it.relativeTo(folder).invariantSeparatorsPath }
                .forEach { file -> folders.mapTo(targets) { targetOfPath("$it/$file") } }
        }
    }
    if (group.isAudio) {
        resourceFilesOnDisk().mapNotNull { file -> places.firstOrNull { isAudioWithin(file.path, it) }?.let { file.path.removePrefix(FILES + it) } }
            .flatMapTo(targets) { rest -> resourceTargets(*places.map { FILES + it + rest }.toTypedArray()) }
    }
    return targets
}

private const val FILES = "files/"
