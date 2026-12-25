/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.code

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NotATool
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import java.io.IOException

/**
 * Deletes a file without a list of its own (Kotlin, the build's, or any other). Undoing it writes the file's bytes back
 * ([RestoreFile]), so one that is no text can be deleted too.
 */
@OptIn(EditorMutation::class)
public object DeleteFile : WriteCommand<DeleteFile.Input> {
    override val name: String = "delete_file"
    override val inputSerializer: KSerializer<Input> = NotATool("DeleteFile")

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.File(input.path)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateFile(input.path)

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateFilePaths(input.path)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = withContext(context.ioDispatcher) {
        try {
            val file = context.codeFiles.fileOf(input.path)?.takeIf { it.isFile } ?: return@withContext Applied.failed(Rejection(CommandProblem.FILE_MISSING, input.path))
            if (file.length() > MAXIMUM_LENGTH) return@withContext Applied.failed(Rejection(CommandProblem.FILE_TOO_LARGE_TO_DELETE, input.path))
            val restored = RestoreFile.Input(input.path, file.readBytes(), isExecutable = file.canExecute())
            context.editing(listOf(input.path)) { context.codeFiles.delete(input.path) }
            context.onFilesChanged()
            Applied(inverse = Invocation(RestoreFile, restored))
        } catch (exception: IOException) {
            Applied.failed(exception)
        }
    }

    /**
     * @param path The file, from the project's root.
     */
    public data class Input(
        val path: String,
    )

    /**
     * The longest file deleted, in bytes, since undoing it needs all of it in memory.
     */
    internal const val MAXIMUM_LENGTH = 64L * 1024 * 1024
}
