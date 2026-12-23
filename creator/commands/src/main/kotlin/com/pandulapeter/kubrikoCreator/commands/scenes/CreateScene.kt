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
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.scenes.SceneNaming
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object CreateScene : WriteCommand<CreateScene.Input> {
    override val name: String = "create_scene"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Scene(input.scene)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = sceneTargets(input.scene)

    override fun validate(context: CommandContext, input: Input): Rejection? = validateRestoring(context, input)
        ?: if (!SceneDocument.isValid(input.content)) Rejection(CommandProblem.SCENE_CONTENT_INVALID) else null

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = SceneNaming.validate(input.scene)?.let(::Rejection) ?: when {
        SceneNaming.reservedFolderOf(input.scene) != null -> Rejection(CommandProblem.SCENE_FOLDER_RESERVED, SceneNaming.reservedFolderOf(input.scene).orEmpty())
        context.scenes.names().any { it.equals(input.scene, ignoreCase = true) } -> Rejection(CommandProblem.SCENE_NAME_TAKEN)
        else -> null
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input.content)

    override suspend fun apply(context: CommandContext, input: Input): Applied =
        context.removingFoldersMade(FolderGroup.SCENES, FolderPaths.parentOf(input.scene)) { change(context, input) }

    private suspend fun change(context: CommandContext, input: Input): Applied {
        val isWritten = withContext(context.ioDispatcher) {
            if (context.scenes.scanNames().any { it.equals(input.scene, ignoreCase = true) }) return@withContext false
            context.scenes.create(input.scene, input.content, input.description)
            true
        }
        if (!isWritten) return Applied.failed(Rejection(CommandProblem.SCENE_NAME_TAKEN))
        return Applied(inverse = Invocation(DeleteScene, DeleteScene.Input(input.scene, isUndoingCreation = true)))
    }

    @Serializable
    public data class Input(
        @SerialName("scene") val scene: String,
        @SerialName("content") val content: String = "[]",
        @SerialName("description") val description: String? = null,
    )
}
