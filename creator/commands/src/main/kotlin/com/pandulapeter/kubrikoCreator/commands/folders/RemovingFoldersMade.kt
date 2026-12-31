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

import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.actors.withParents
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NotATool
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.withContext

/**
 * Makes [change], which puts something of [group] in [folder], whose undo also deletes the folders that were made for it,
 * as long as nothing else is in them. Which are there is looked up on the disk ([refreshFolders]).
 *
 * @param isRestoring Whether [folder] may be named like one that is there but for its capitals, as what undoing puts back may be.
 */
internal suspend fun CommandContext.removingFoldersMade(group: FolderGroup, folder: String, isRestoring: Boolean = false, change: suspend () -> Applied): Applied {
    val wanted = if (folder.isEmpty()) emptySet() else setOf(folder).withParents()
    if (wanted.isNotEmpty()) refreshFolders(group)
    if (!isRestoring && group.folderedKind == null) validateFolderToMake(group, folder)?.let { return Applied.failed(it) }
    val existing = if (wanted.isEmpty()) emptySet() else knownFoldersOf(group).mapTo(HashSet()) { it.lowercase() }
    val made = wanted.filter { it.lowercase() !in existing }
    val applied = change()
    // A Scene's or page's store knows the folders it made for it, while a sound is a file like any other.
    if (made.isNotEmpty() && group.isAudio) refreshFolders(group)
    val inverse = applied.inverse
    if (made.isEmpty() || inverse == null || applied.isUnchanged) return applied
    val removing = Invocation(RemoveEmptyFolders, RemoveEmptyFolders.Input(group, made))
    return applied.copy(inverse = Invocation(CompositeCommand, CompositeCommand.Input(listOf(inverse.copy(isRestoring = true), removing))))
}

/**
 * The folders of [group], those of definitions without leaving the thread their changes are confined to.
 */
private suspend fun CommandContext.knownFoldersOf(group: FolderGroup): Set<String> =
    if (group.folderedKind == null) withContext(ioDispatcher) { existingFoldersOf(group) } else existingFoldersOf(group)

/**
 * [removingFoldersMade] for a [change] that puts a file at [path], from `composeResources`: only a sound's or music's
 * folders are real ones, and the ones it is put in are known at once, before the next resource scan.
 */
internal suspend fun CommandContext.removingAudioFoldersMade(path: String, isRestoring: Boolean = false, change: suspend () -> Applied): Applied {
    val group = ResourceKind.of(path)?.let(FolderGroup::of)?.takeIf { it.isAudio } ?: return change()
    return removingFoldersMade(group, ResourceKind.audioFolderOf(path), isRestoring, change)
}

/**
 * Deletes the folders at [Input.paths] that hold nothing, or, undone, makes those that are gone.
 */
@OptIn(EditorMutation::class)
internal object RemoveEmptyFolders : WriteCommand<RemoveEmptyFolders.Input> {
    override val name = "remove_empty_folders"
    override val description = ""
    override val inputSerializer = NotATool<Input>("RemoveEmptyFolders")

    /**
     * None: a folder holding nothing is no file another step could have written.
     */
    override fun target(context: CommandContext, input: Input): CommandTarget? = null

    override fun validate(context: CommandContext, input: Input): Rejection? = null

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val topDown = input.paths.sortedBy { it.length }
        if (input.isMaking) {
            topDown.forEach { context.createFolder(input.group, it) }
        } else {
            context.refreshFolders(input.group)
            topDown.asReversed().forEach { path ->
                // Deleting a folder takes the empty ones in it along, which someone else may have made.
                if (context.knownFoldersOf(input.group).none { it != path && FolderPaths.isWithin(it, path) }) context.deleteFolder(input.group, path)
            }
        }
        return Applied(inverse = Invocation(RemoveEmptyFolders, input.copy(isMaking = !input.isMaking)))
    }

    data class Input(
        val group: FolderGroup,
        val paths: List<String>,
        val isMaking: Boolean = false,
    )
}
