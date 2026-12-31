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
import com.pandulapeter.kubrikoCreator.code.CodeFiles
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NotATool
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.withUnixLineBreaks
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import java.io.IOException

/**
 * Saves a text file as the code editor has it, only over what the editor knows of: a file that has come to hold something else
 * is left alone, for the user to choose. The watcher reports it as a file changed outside, so everything follows it the same way.
 */
@OptIn(EditorMutation::class)
public object WriteCode : WriteCommand<WriteCode.Input> {
    override val name: String = "write_code"
    override val inputSerializer: KSerializer<Input> = NotATool("WriteCode")

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.File(input.path)

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input.text.orEmpty()) + retainedBytesOf(input.known.orEmpty())

    override fun validate(context: CommandContext, input: Input): Rejection? = when {
        context.codeFiles.fileOf(input.path) == null -> Rejection(CommandProblem.CODE_UNREADABLE, input.path)
        input.text != null && !input.isExact && !CodeFiles.canHold(input.text) -> Rejection(CommandProblem.CODE_NOT_SHOWN_AGAIN, input.path)
        else -> null
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied = withContext(context.ioDispatcher) {
        val found = when (val file = context.codeFiles.read(input.path)) {
            is CodeFile.Text -> file
            CodeFile.Gone -> null
            CodeFile.NotText, CodeFile.TooLong, CodeFile.Unreadable -> return@withContext Applied.failed(Rejection(CommandProblem.CODE_UNREADABLE, input.path))
        }
        val text = input.text?.withUnixLineBreaks()
        when {
            found?.text == text -> Applied(inverse = null, isUnchanged = true)
            found?.text != input.known -> Applied.failed(Rejection(CommandProblem.CODE_CHANGED, input.path))
            else -> try {
                val previous = found?.let { context.codeFiles.readExactly(input.path) }
                // Changed or deleted since it was read, which the undo wouldn't bring back.
                if (previous?.withUnixLineBreaks() != found?.text) return@withContext Applied.failed(Rejection(CommandProblem.CODE_CHANGED, input.path))
                context.editing(listOf(input.path)) {
                    input.text?.let { context.codeFiles.write(input.path, it, input.hasWindowsLineBreaks, input.isExact) } ?: context.codeFiles.delete(input.path)
                }
                if (found == null || input.text == null) context.onFilesChanged()
                if (found == null) context.movedFiles.forget(input.path)
                Applied(inverse = Invocation(WriteCode, Input(input.path, previous, known = text, isExact = true)))
            } catch (exception: IOException) {
                Applied.failed(exception)
            }
        }
    }

    /**
     * @param path The file, from the project's root.
     * @param text What it holds from now on, with `\n` line breaks, or null to delete it, as undoing its creation does.
     * @param known What it held when it was last read, or null if there was none, so that it is created.
     * @param hasWindowsLineBreaks Which line breaks the file gets when it is created; one that is there keeps its own.
     * @param isExact Whether [text] is what the file held, to be put back with its line breaks.
     */
    public data class Input(
        val path: String,
        val text: String?,
        val known: String?,
        val hasWindowsLineBreaks: Boolean = false,
        internal val isExact: Boolean = false,
    )
}
