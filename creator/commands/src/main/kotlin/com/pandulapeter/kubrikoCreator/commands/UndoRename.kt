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

import com.pandulapeter.kubrikoCreator.actors.NameTransform
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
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

    override fun withNames(input: Input, transform: NameTransform): Input = input.copy(undo = input.undo.withNames(transform))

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
 * what has come to name the thing meanwhile follow it, as [following] says, but not what named it so before [change]. Should
 * that not be found out after [change] was made, nothing more follows, as [change] stays made and can be undone.
 */
internal suspend fun CommandContext.undoneByFollowing(following: Following, change: suspend () -> Applied): Applied {
    val named = following.back(this)
    val applied = change()
    val undo = applied.inverse ?: return applied
    val left = try {
        named.targets + leftOnDisk(named, undo)
    } catch (exception: CancellationException) {
        throw exception
    } catch (_: Exception) {
        return applied
    }
    return applied.copy(inverse = Invocation(UndoRename, UndoRename.Input(undo.copy(isRestoring = true), following, left)))
}

/**
 * The Scenes and pages that named the thing so before the change [undo] undoes, found once it is made: all that name it so
 * now, apart from those the change made name it so, which [undo] puts back as they were, and so are left alone all the same.
 */
private suspend fun CommandContext.leftOnDisk(named: FollowedPlaces, undo: Invocation<*>): Set<CommandTarget> {
    val find = named.onDisk ?: return emptySet()
    return withContext(ioDispatcher) {
        val putBack = undo.targets(this@leftOnDisk).filter { it is CommandTarget.Scene || it is CommandTarget.Page || it is CommandTarget.Document }
        find().targets + putBack
    }
}
