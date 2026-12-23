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

import kotlinx.serialization.KSerializer

/**
 * What undoes a rename or move (and, undone in turn, makes it again): it moves the thing back and puts back what followed
 * it ([Input.undo]), and then makes what has come to name the thing since, such as an Actor an agent wrote into a Scene
 * file, follow it too ([FollowNames]). Kubriko Creator's own building block; not a tool.
 */
internal object UndoRename : WriteCommand<UndoRename.Input> {
    override val name = "undo_rename"
    override val description = ""
    override val inputSerializer: KSerializer<Input> = NotATool("UndoRename")

    override fun commandName(input: Input) = input.undo.commandName

    override fun target(context: CommandContext, input: Input) = input.undo.target(context)

    override fun targets(context: CommandContext, input: Input) = input.undo.targets(context)

    override fun validate(context: CommandContext, input: Input) = input.undo.validate(context)

    override fun retainedBytes(input: Input): Long = input.undo.retainedBytes + retainedBytesOf(input.left)

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.undoneByFollowing(input.following.reversed) {
        CompositeCommand.apply(context, CompositeCommand.Input(listOf(input.undo, Invocation(FollowNames, FollowNames.Input(input.following, input.left)))))
    }

    /**
     * @param left What named the thing by the name it is losing before it was called that, which goes on doing so.
     */
    data class Input(
        val undo: Invocation<*>,
        val following: Following,
        val left: Set<CommandTarget>,
    )
}

/**
 * Makes [change], which renames or moves something and puts everything back when it is undone, and whose undo then makes
 * what has come to name the thing meanwhile follow it, as [following] says, but not what named it so before [change].
 */
internal suspend fun CommandContext.undoneByFollowing(following: Following, change: suspend () -> Applied): Applied {
    val left = following.back(this).targets
    val applied = change()
    val undo = applied.inverse ?: return applied
    return applied.copy(inverse = Invocation(UndoRename, UndoRename.Input(undo.copy(isRestoring = true), following, left)))
}
