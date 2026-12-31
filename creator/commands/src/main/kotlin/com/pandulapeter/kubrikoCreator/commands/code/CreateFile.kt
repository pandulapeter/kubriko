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

import com.pandulapeter.kubrikoCreator.code.CodeFile
import com.pandulapeter.kubrikoCreator.code.FileNaming
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NotATool
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.commands.toRejection
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import java.io.IOException

/**
 * Makes a text file for the user to go on with in the code editor, never over one that is there. Undoing it deletes the file
 * only while it holds what it was made with ([WriteCode]).
 */
@OptIn(EditorMutation::class)
public object CreateFile : WriteCommand<CreateFile.Input> {
    override val name: String = "create_file"
    override val inputSerializer: KSerializer<Input> = NotATool("CreateFile")

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.File(input.path)

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input.text)

    override fun validate(context: CommandContext, input: Input): Rejection? = FileNaming.validateNew(input.path, context.knownFolderOf(input.path))?.toRejection() ?: context.validateNewFilePath(input.path)

    override suspend fun apply(context: CommandContext, input: Input): Applied = withContext(context.ioDispatcher) {
        if (context.codeFiles.read(input.path) != CodeFile.Gone || context.codeFiles.fileOf(input.path)?.exists() == true) {
            return@withContext Applied.failed(Rejection(CommandProblem.FILE_TAKEN, input.path))
        }
        context.validateProjectFolderOnDisk(input.path)?.let { return@withContext Applied.failed(it) }
        try {
            context.editing(listOf(input.path)) { context.codeFiles.write(input.path, input.text) }
        } catch (exception: IOException) {
            return@withContext Applied.failed(exception)
        }
        context.movedFiles.forget(input.path)
        context.onFilesChanged()
        Applied(inverse = Invocation(WriteCode, WriteCode.Input(input.path, text = null, known = input.text)))
    }

    /**
     * @param path The file, from the project's root.
     * @param text What it holds, with `\n` line breaks.
     */
    public data class Input(
        val path: String,
        val text: String,
    )
}
