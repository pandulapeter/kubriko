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
import com.pandulapeter.kubrikoCreator.foundation.writeBytesAtomically
import com.pandulapeter.kubrikoCreator.project.ProjectRoot
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import java.io.IOException

/**
 * Writes a deleted file back with the bytes it had, as executable as it was, never over one that has come to be there: what undoes [DeleteFile].
 */
@OptIn(EditorMutation::class)
internal object RestoreFile : WriteCommand<RestoreFile.Input> {
    override val name: String = "restore_file"
    override val inputSerializer: KSerializer<Input> = NotATool("RestoreFile")

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.File(input.path)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateFreeFilePath(input.path)

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateFilePaths(input.path)

    override fun retainedBytes(input: Input): Long = input.bytes.size.toLong()

    override suspend fun apply(context: CommandContext, input: Input): Applied = withContext(context.ioDispatcher) {
        val file = context.codeFiles.fileOf(input.path)
        if (file == null || file.exists()) return@withContext Applied.failed(Rejection(CommandProblem.FILE_TAKEN, input.path))
        try {
            ProjectRoot.requirePresent(context.project.rootDirectory)
            context.editing(listOf(input.path)) {
                file.parentFile.mkdirs()
                file.writeBytesAtomically(input.bytes)
                if (input.isExecutable) file.setExecutable(true)
            }
        } catch (exception: IOException) {
            return@withContext Applied.failed(exception)
        }
        context.movedFiles.forget(input.path)
        context.onFilesChanged()
        Applied(inverse = Invocation(DeleteFile, DeleteFile.Input(input.path)))
    }

    class Input(
        val path: String,
        val bytes: ByteArray,
        val isExecutable: Boolean = false,
    )
}
