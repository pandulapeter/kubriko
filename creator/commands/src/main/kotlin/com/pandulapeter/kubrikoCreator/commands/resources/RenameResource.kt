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
import com.pandulapeter.kubrikoCreator.actors.renamingResources
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.FollowedPlaces
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.folders.removingAudioFoldersMade
import com.pandulapeter.kubrikoCreator.commands.followInSavedGames
import com.pandulapeter.kubrikoCreator.commands.followInTypes
import com.pandulapeter.kubrikoCreator.commands.following
import com.pandulapeter.kubrikoCreator.commands.screenplay.projectPathOf
import com.pandulapeter.kubrikoCreator.commands.screenplay.withMentionsFollowed
import com.pandulapeter.kubrikoCreator.commands.thenRestoring
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.moveWithoutReplacing
import com.pandulapeter.kubrikoCreator.screenplay.PathMove
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File

@OptIn(EditorMutation::class)
public object RenameResource : WriteCommand<RenameResource.Input> {
    override val name: String = "rename_resource"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = context.resourceTarget(input.newPath)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = context.resourceTargets(input.path, input.newPath)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateExistingResource(input.path)
        ?: validateRenamed(input.path, input.newPath)
        ?: validateRestoring(context, input)
        ?: context.validateNewResource(input.newPath, except = input.path)

    /**
     * Checks only that the file stays what it is: undoing a rename comes right after it, before the resource scan that
     * knows the new name, brings back a name that may break today's rules, and applying checks the files on disk anyway.
     */
    override fun validateRestoring(context: CommandContext, input: Input): Rejection? {
        val extension = input.path.substringAfterLast('.', "")
        return when {
            ResourceKind.of(input.path) == null -> Rejection(LookupProblem.RESOURCE_MISSING, input.path)
            ResourceKind.of(input.newPath) != ResourceKind.of(input.path) || input.newPath.substringAfterLast('.', "") != extension -> Rejection(CommandProblem.RESOURCE_KIND_CHANGED, extension)
            else -> null
        }
    }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied =
        context.undoneByFollowing(following(input.path, input.newPath) { from, to -> placesNamingFile(from, to) }) {
            context.removingAudioFoldersMade(input.newPath) { change(context, input, isFollowed = true) }
        }

    private suspend fun CommandContext.placesNamingFile(from: String, to: String): FollowedPlaces {
        val files = withContext(ioDispatcher) { resourceFilesAt(to) }
        return placesNamingResources(mapOf(from to to), files.map { PathMove(projectPathOf(movedResourceFile(it, to, from)), projectPathOf(it)) })
    }

    override suspend fun restore(context: CommandContext, input: Input): Applied =
        context.removingAudioFoldersMade(input.newPath, isRestoring = true) { change(context, input, isFollowed = false) }

    /**
     * @param isFollowed Whether what uses the file follows it, rather than only the files moving.
     */
    private suspend fun change(context: CommandContext, input: Input, isFollowed: Boolean): Applied {
        val files = withContext(context.ioDispatcher) { context.resourceFilesOnDisk() }
        if (files.isTaken(input.newPath, except = input.path)) return Applied.failed(Rejection(CommandProblem.RESOURCE_TAKEN, input.newPath))
        val moves = withContext(context.ioDispatcher) { context.moveResource(files.at(input.path), input.path, input.newPath) }
            ?: return Applied.failed(Rejection(CommandProblem.RESOURCE_NOT_MOVED, input.path))
        if (moves.isEmpty()) return Applied.failed(Rejection(LookupProblem.RESOURCE_MISSING, input.path))
        context.virtualFoldersOf(ResourceKind.of(input.path))?.let { folders ->
            withContext(context.ioDispatcher) { folders.rename(ResourceKind.nameOf(input.path), ResourceKind.nameOf(input.newPath)) }
        }
        if (ResourceKind.of(input.path) == ResourceKind.SPRITE) context.onSpriteImagesChanged()
        context.onFilesChanged()
        val movingBack = Invocation(RenameResource, Input(input.newPath, input.path))
        if (!isFollowed) return Applied(inverse = movingBack)
        context.reportNamedInCode(input.path, input.newPath)
        val renames = mapOf(input.path to input.newPath)
        val restoring = context.followInTypes(renamingResources(renames)) + listOfNotNull(context.followInScenes(renames)) + context.followInSavedGames(renames)
        return context.withMentionsFollowed(moves, Applied(inverse = movingBack.thenRestoring(restoring)))
    }

    /**
     * Moves [files] (each at [path] from its `composeResources` folder) to [newPath], moving back those moved already
     * when one can't be, and records the moves ([CommandContext.movedFiles]) at once, so a file shown is never taken for
     * deleted.
     *
     * @return How the files moved, by their paths from the project's root, or null if one couldn't be moved.
     */
    private fun CommandContext.moveResource(files: List<File>, path: String, newPath: String): List<PathMove>? {
        val moved = ArrayList<Pair<File, File>>()
        files.forEach { file ->
            val target = movedResourceFile(file, path, newPath)
            if (!file.moveWithoutReplacing(target)) {
                moveBack(moved)
                return null
            }
            scenes.ownWrites.record(file)
            scenes.ownWrites.record(target)
            moved += file to target
        }
        return moved.map { (from, to) -> PathMove(projectPathOf(from), projectPathOf(to)) }.onEach { movedFiles.record(it.from, it.to) }
    }

    @Serializable
    public data class Input(
        @SerialName("path") val path: String,
        @SerialName("newPath") val newPath: String,
    )
}
