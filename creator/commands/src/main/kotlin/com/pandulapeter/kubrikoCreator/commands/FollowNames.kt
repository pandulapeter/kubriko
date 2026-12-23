/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer

/**
 * Makes what names a renamed or moved thing by its former name follow it ([Following.back]), apart from what is left as it
 * is ([Input.left]): the last part of [UndoRename]. Whatever goes wrong is said in the console, since the thing itself is
 * back already. Kubriko Creator's own building block; not a tool.
 */
internal object FollowNames : WriteCommand<FollowNames.Input> {
    override val name = "follow_names"
    override val description = ""
    override val inputSerializer: KSerializer<Input> = NotATool("FollowNames")

    /**
     * None: what it changes is known once it applies, and what undoes it names that.
     */
    override fun target(context: CommandContext, input: Input): CommandTarget? = null

    override fun validate(context: CommandContext, input: Input): Rejection? = null

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input.left)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val applied = try {
            val parts = input.following.back(context).withOnDisk(context.ioDispatcher).without(input.left).asParts()
            if (parts.isEmpty()) return Applied(inverse = null, isUnchanged = true)
            CompositeCommand.apply(context, CompositeCommand.Input(parts))
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Applied.failed(Rejection(CommandProblem.FAILED, exception.message ?: exception.toString()))
        }
        val failure = applied.failure ?: return applied
        context.report(ConsoleEntry.Status(failure.reason, isError = true, arguments = failure.arguments))
        return Applied(inverse = null, isUnchanged = true)
    }

    data class Input(
        val following: Following,
        val left: Set<CommandTarget>,
    )
}
