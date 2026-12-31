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

import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.NameTransform

/**
 * A command that changes the project. It is validated before it is applied, and applying it returns the command that
 * reverts it, which is what undo and redo run.
 */
public interface WriteCommand<I> : EditorCommand<I> {

    /**
     * Whether the change throws work away for good (it can't be undone), so that AI clients ask before making it.
     */
    public val isDestructive: Boolean get() = false

    /**
     * Whether the undo steps recorded before the change still apply to what it changed, though it has none of its own.
     */
    public val keepsUndoSteps: Boolean get() = false

    /**
     * The tool name the change [input] describes is recorded and named under: [name], unless it depends on the input.
     */
    public fun commandName(input: I): String = name

    /**
     * Everything the command with [input] changes: its [target], unless it changes more than one thing.
     */
    public fun targets(context: CommandContext, input: I): Set<CommandTarget> = setOfNotNull(target(context, input))

    /**
     * [input], asked for where the [type] was shown as it was before, with what its indexes named where it is now, or null when
     * that is gone. A command whose input names a type, or something in one by an index, has to say, or it would change what has
     * come to be there since, or nothing once the type is renamed (`CommandFollowingTest` checks it).
     */
    public fun followed(input: I, type: FollowedType): I? = input

    /**
     * What [input] edits, if it gives a whole value for one that was shown, so that only what it changed of that is changed:
     * [found] is the input [followed] made of it. Null for one that gives no such value, or when there is none to put it onto.
     */
    public fun edit(input: I, found: I, type: FollowedType): FollowedEdit<I, *>? = null

    /**
     * Why [input] can't be applied to the project as it is now, or null if it can.
     */
    public fun validate(context: CommandContext, input: I): Rejection?

    /**
     * Why an AI's tool call with [input] is refused before [validate], for what only the user may do: run, unlike
     * [validate], only for tool calls, and may read the disk.
     */
    public suspend fun validateCall(context: CommandContext, input: I): Rejection? = null

    /**
     * [input] with what [apply] needs that takes waiting for something else than the project, such as the running game: asked
     * for before the change lock is held, so that no other change waits for it too. What [validate] refuses needs nothing.
     */
    public suspend fun prepared(context: CommandContext, input: I): I = input

    /**
     * Why [input], made by undoing or redoing a change, can't restore what was there before. What was there may refer to
     * types, Scenes, or sounds deleted since, which is valid to keep though not to create, so a command whose input holds
     * such content checks only the structure here (that its type, Event, or Scene exists, and that names don't clash).
     */
    public fun validateRestoring(context: CommandContext, input: I): Rejection? = validate(context, input)

    /**
     * Makes the change [input] describes, which [validate] has accepted.
     */
    public suspend fun apply(context: CommandContext, input: I): Applied

    /**
     * Makes the change [input] describes when undoing or redoing one, which [validateRestoring] has accepted. A command that
     * renames or moves something only moves it then: the steps beside it put back what followed it, and what has come to name
     * it since follows it separately ([undoneByFollowing]), while following again would also change what named the other name
     * before.
     */
    public suspend fun restore(context: CommandContext, input: I): Applied = apply(context, input)

    /**
     * [input], held by an undo step, with the Blocks it puts back naming things as [transform] has them.
     */
    public fun withNames(input: I, transform: NameTransform): I = input

    /**
     * Consecutive changes with the same non-null key are undone together, so that typing into one field is a single step.
     */
    public fun mergeKey(input: I): Any? = null

    /**
     * About how many bytes [input] keeps in memory while an undo step holds it, so that the history keeps to its budget
     * ([HISTORY_BYTES]): a command whose input holds files, texts, Actors' states, or definitions counts them
     * ([retainedBytesOf]), and one that only names things says 0. It has no default, so that no command forgets to.
     */
    public fun retainedBytes(input: I): Long
}
