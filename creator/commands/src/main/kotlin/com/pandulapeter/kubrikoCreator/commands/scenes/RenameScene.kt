/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.scenes

import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.removingFoldersMade
import com.pandulapeter.kubrikoCreator.commands.following
import com.pandulapeter.kubrikoCreator.commands.screenplay.projectPathOf
import com.pandulapeter.kubrikoCreator.commands.screenplay.withMentionsFollowed
import com.pandulapeter.kubrikoCreator.commands.thenRestoring
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneNaming
import com.pandulapeter.kubrikoCreator.screenplay.PathMove
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object RenameScene : WriteCommand<RenameScene.Input> {
    override val name: String = "rename_scene"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Scene(input.newName)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = setOf(CommandTarget.Scene(input.scene), CommandTarget.Scene(input.newName))

    override fun validate(context: CommandContext, input: Input): Rejection? = when {
        !context.scenes.exists(input.scene) -> context.missingScene(input.scene)
        else -> validateRenamed(input.scene, input.newName) ?: SceneNaming.validate(input.newName)?.let(::Rejection) ?: validateFreeName(context, input)
    }

    private fun validateFreeName(context: CommandContext, input: Input): Rejection? = when {
        SceneNaming.reservedFolderOf(input.newName) != null -> Rejection(CommandProblem.SCENE_FOLDER_RESERVED, SceneNaming.reservedFolderOf(input.newName).orEmpty())
        context.scenes.names().any { it != input.scene && it.equals(input.newName, ignoreCase = true) } -> Rejection(CommandProblem.SCENE_NAME_TAKEN)
        else -> null
    }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied =
        context.undoneByFollowing(following(input.scene, input.newName) { from, to -> placesNamingScenes(mapOf(from to to)) }) {
            context.removingFoldersMade(FolderGroup.SCENES, FolderPaths.parentOf(input.newName)) { change(context, input, isFollowed = true) }
        }

    override suspend fun restore(context: CommandContext, input: Input): Applied =
        context.removingFoldersMade(FolderGroup.SCENES, FolderPaths.parentOf(input.newName)) { change(context, input, isFollowed = false) }

    /**
     * @param isFollowed Whether what names the Scene follows, rather than only its file moving.
     */
    private suspend fun change(context: CommandContext, input: Input, isFollowed: Boolean): Applied {
        val isTaken = withContext(context.ioDispatcher) { context.scenes.scanNames().any { it != input.scene && it.equals(input.newName, ignoreCase = true) } }
        if (isTaken) return Applied.failed(Rejection(CommandProblem.SCENE_NAME_TAKEN))
        val from = withContext(context.ioDispatcher) { context.projectPathOf(context.scenes.fileOf(input.scene)) }
        val renamed = mapOf(input.scene to input.newName)
        if (context.moveScenes(renamed) != null) return Applied(inverse = null, failure = sceneNotMoved(input.scene))
        val movingBack = Invocation(RenameScene, Input(input.newName, input.scene))
        if (!isFollowed) return Applied(inverse = movingBack)
        val restoring = context.followScenes(renamed)
        val to = withContext(context.ioDispatcher) { context.projectPathOf(context.scenes.fileOf(input.newName)) }
        return context.withMentionsFollowed(listOf(PathMove(from, to)), Applied(inverse = movingBack.thenRestoring(restoring)))
    }

    @Serializable
    public data class Input(
        @SerialName("scene") val scene: String,
        @SerialName("newName") val newName: String,
    )
}
