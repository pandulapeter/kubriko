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
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object MoveFolder : WriteCommand<MoveFolder.Input> {
    override val name: String = "move_folder"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = context.folderTarget(input.group, input.newPath)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = context.folderTargets(input.group, input.path, input.newPath)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateFolder(input.group, input.path)
        ?: when {
            input.path.isEmpty() -> Rejection(CommandProblem.FOLDER_TOP)
            FolderPaths.isWithin(input.folder, input.path) -> Rejection(CommandProblem.FOLDER_INTO_ITSELF, input.path)
            FolderPaths.parentOf(input.path) == input.folder -> Rejection(CommandProblem.FOLDER_ALREADY_THERE, input.path)
            else -> context.validateFolderRelocation(input.group, input.path, input.newPath)
        }

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? =
        context.validateFolder(input.group, input.path, context.existingFoldersOf(input.group)) ?: context.validateRestoredFolder(input.group, input.newPath)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = change(context, input, isFollowed = true)

    override suspend fun restore(context: CommandContext, input: Input): Applied = change(context, input, isFollowed = false)

    private suspend fun change(context: CommandContext, input: Input, isFollowed: Boolean) =
        context.relocateFolder(input.group, input.path, input.newPath, isFollowed, movingBack = Invocation(MoveFolder, Input(input.group, input.newPath, FolderPaths.parentOf(input.path))))

    @Serializable
    public data class Input(
        @SerialName("group") val group: FolderGroup,
        @SerialName("path") val path: String,
        @SerialName("folder") val folder: String,
    ) {
        /**
         * Where the folder is once it moved.
         */
        val newPath: String get() = FolderPaths.child(folder, FolderPaths.nameOf(path))
    }
}
