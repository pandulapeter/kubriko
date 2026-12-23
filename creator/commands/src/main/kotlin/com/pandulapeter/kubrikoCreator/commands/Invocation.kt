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

import com.pandulapeter.kubrikoCreator.context.RelationSubject

/**
 * A [WriteCommand] together with its input, ready to be validated and applied.
 *
 * @param isRestoring Whether it undoes or redoes a change, restoring what was there ([WriteCommand.restore]),
 *   rather than being a new one.
 * @param expected What the user saw at the places its input names by their indices, for a change of an Event or a Block:
 *   it is refused if something else is there by the time it is applied. An AI's has none, since it read the type itself.
 */
public data class Invocation<I>(
    val command: WriteCommand<I>,
    val input: I,
    val isRestoring: Boolean = false,
    val expected: ExpectedPlaces? = null,
) {
    internal val commandName get() = command.commandName(input)

    internal fun target(context: CommandContext) = command.target(context, input)

    internal fun targets(context: CommandContext) = command.targets(context, input)

    internal val retainedBytes: Long get() = command.retainedBytes(input)

    /**
     * Whether [next], made right after this, is undone together with it: both have the same non-null
     * [WriteCommand.mergeKey].
     */
    internal fun mergesWith(next: Invocation<*>): Boolean = next.command == command && command.mergeKey(input)?.let { it == command.mergeKey(castInput(next)) } == true

    @Suppress("UNCHECKED_CAST")
    private fun castInput(other: Invocation<*>) = other.input as I

    internal fun validate(context: CommandContext): Rejection? =
        if (isRestoring) command.validateRestoring(context, input) else expected?.validate(context) ?: command.validate(context, input)

    /**
     * This as a step of the history, which finds what its undo left, whatever the user saw when asking for it.
     */
    internal fun restoring() = copy(isRestoring = true, expected = null)

    internal suspend fun validateCall(context: CommandContext) = command.validateCall(context, input)

    internal suspend fun apply(context: CommandContext) = if (isRestoring) command.restore(context, input) else command.apply(context, input)

    /**
     * What this deletes, if it is a delete ([DeletingCommand]).
     */
    @Suppress("UNCHECKED_CAST")
    public val deletedSubject: RelationSubject? get() = (command as? DeletingCommand<I>)?.subject(input)
}
