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

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object CreateFolder : WriteCommand<CreateFolder.Input> {
    override val name: String = "create_folder"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = context.folderTarget(input.group, input.path)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateNewFolder(input.group, input.path)

    /**
     * Accepts a folder that is still there: deleting one leaves its directory while a file nothing lists is in it (a
     * `.DS_Store`, or an image another page shows), and undoing that delete has to go on.
     * Nor does it mind the folder's name, which the user may have given it outside Kubriko Creator.
     */
    override fun validateRestoring(context: CommandContext, input: Input): Rejection? =
        if (input.path in context.existingFoldersOf(input.group)) null else context.validateRestoredFolder(input.group, input.path)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied =
        context.rejectionOfFolderOnDisk(input.group, input.path)?.let(Applied::failed) ?: restore(context, input)

    override suspend fun restore(context: CommandContext, input: Input): Applied {
        context.createFolder(input.group, input.path)
        return Applied(inverse = Invocation(DeleteFolder, DeleteFolder.Input(input.group, input.path, keepsContents = true)))
    }

    @Serializable
    public data class Input(
        @SerialName("group") val group: FolderGroup,
        @SerialName("path") val path: String,
    )
}
