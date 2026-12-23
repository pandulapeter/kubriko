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
import com.pandulapeter.kubrikoCreator.context.RelationSubject

/**
 * A [WriteCommand] together with its input, ready to be validated and applied.
 *
 * @param isRestoring Whether it undoes or redoes a change, restoring what was there ([WriteCommand.restore]),
 *   rather than being a new one.
 * @param asked What the user saw when asking for it, whose indexes its input has. An AI's has none, since it read the type
 *   itself.
 */
public data class Invocation<I>(
    val command: WriteCommand<I>,
    val input: I,
    val isRestoring: Boolean = false,
    val asked: Asked? = null,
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

    internal fun validate(context: CommandContext): Rejection? {
        if (isRestoring) return command.validateRestoring(context, input)
        val followed = followed(context) ?: return changedMeanwhile()
        return command.validate(context, followed.input)
    }

    /**
     * This about what it was [asked] for, where that is now, or null when it is gone. A type that is gone is left for the
     * command to refuse.
     */
    internal fun followed(context: CommandContext): Invocation<I>? {
        val shown = asked?.shown?.takeIf { !isRestoring } ?: return this
        val blockTypes = context.blockTypes ?: return this
        val type = FollowedType.of(shown, blockTypes.types.value, blockTypes.projectBlocks.value) { now -> !context.userEdits.areAllBetween(shown, now) } ?: return this
        return followed(type)
    }

    /**
     * This about what it names where that is now in [type], or null when it is gone.
     */
    internal fun followed(type: FollowedType): Invocation<I>? = command.followed(input, type)?.let { copy(input = it) }

    /**
     * Why this can't be made once what it was [asked] for is gone.
     */
    internal fun changedMeanwhile() = Rejection(CommandProblem.CHANGED_MEANWHILE, asked?.shown?.name.orEmpty())

    /**
     * This as a step of the history, which finds what its undo left, whatever the user saw when asking for it.
     */
    internal fun restoring() = copy(isRestoring = true, asked = null)

    internal suspend fun validateCall(context: CommandContext) = command.validateCall(context, input)

    internal suspend fun apply(context: CommandContext) = if (isRestoring) command.restore(context, input) else command.apply(context, input)

    /**
     * What this deletes, if it is a delete ([DeletingCommand]).
     */
    @Suppress("UNCHECKED_CAST")
    public val deletedSubject: RelationSubject? get() = (command as? DeletingCommand<I>)?.subject(input)
}
