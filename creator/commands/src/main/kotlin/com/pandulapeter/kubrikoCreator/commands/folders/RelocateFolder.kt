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
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Moves a folder into another under a new name, which moving and renaming it one after the other would do through a path
 * something else may be at.
 */
@OptIn(EditorMutation::class)
public object RelocateFolder : WriteCommand<RelocateFolder.Input> {
    override val name: String = "relocate_folder"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = context.folderTarget(input.group, input.newPath)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = context.folderTargets(input.group, input.path, input.newPath)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateFolder(input.group, input.path) ?: when {
        input.path.isEmpty() -> Rejection(CommandProblem.FOLDER_TOP)
        else -> validateRenamed(input.path, input.newPath, isCaseOnlyRefused = true)
            ?: Rejection(CommandProblem.FOLDER_INTO_ITSELF, input.path).takeIf { FolderPaths.isWithin(input.newPath, input.path) }
            ?: FolderPaths.validateName(FolderPaths.nameOf(input.newPath))?.let(::Rejection)
            ?: context.validateFolderRelocation(input.group, input.path, input.newPath)
    }

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? =
        context.validateFolder(input.group, input.path) ?: context.validateRestoredFolder(input.group, input.newPath)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = change(context, input, isFollowed = true)

    override suspend fun restore(context: CommandContext, input: Input): Applied = change(context, input, isFollowed = false)

    private suspend fun change(context: CommandContext, input: Input, isFollowed: Boolean) =
        context.relocateFolder(input.group, input.path, input.newPath, isFollowed, movingBack = Invocation(RelocateFolder, Input(input.group, input.newPath, input.path)))

    @Serializable
    public data class Input(
        @SerialName("group") val group: FolderGroup,
        @SerialName("path") val path: String,
        @SerialName("newPath") val newPath: String,
    )
}
