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
import com.pandulapeter.kubrikoCreator.actors.KotlinWordHistory
import com.pandulapeter.kubrikoCreator.actors.NameTransform
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.context.RelationSubject

/**
 * A [WriteCommand] together with its input, ready to be validated and applied.
 *
 * @param isRestoring Whether it undoes or redoes a change, restoring what was there ([WriteCommand.restore]),
 *   rather than being a new one.
 * @param asked What the user saw when asking for it, whose indexes its input has. An AI's has none, since it read the type
 *   itself.
 * @param renameCount How many renames of hand-written functions had been seen ([KotlinWordHistory.renamed]) when what it puts back
 *   was there.
 */
public data class Invocation<I>(
    val command: WriteCommand<I>,
    val input: I,
    val isRestoring: Boolean = false,
    val asked: Asked? = null,
    internal val renameCount: Int = 0,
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
        return when (val followed = followed(context)) {
            is Followed.To -> command.validate(context, followed.invocation.input)
            is Followed.Refused -> followed.rejection
        }
    }

    /**
     * This about what it was [asked] for, where that is now, unless it is gone or was changed in a way this can't be put
     * together with. A type that is gone is left for the command to refuse.
     */
    internal fun followed(context: CommandContext): Followed<I> {
        val asked = asked?.takeIf { !isRestoring } ?: return Followed.To(this)
        val blockTypes = context.blockTypes ?: return Followed.To(this)
        val type = FollowedType.of(asked.shown, blockTypes.types.value, blockTypes.model.value.definitions) ?: return Followed.To(this)
        val found = followed(type) ?: return Followed.Refused(Rejection(CommandProblem.CHANGED_MEANWHILE, asked.shown.name))
        val edit = command.edit(input, found.input, type) ?: return Followed.To(found)
        return merged(context.userEdits.rebased(edit, asked), asked)
    }

    private fun <T : Any> merged(edit: FollowedEdit<I, T>, asked: Asked): Followed<I> {
        val merged = withChangesOf(edit.serializer, edit.shown, edit.changed, edit.now)
        return if (merged.problem == null) Followed.To(copy(input = edit.input(merged.value)), edit) else Followed.Refused(Rejection(merged.problem, asked.shown.name))
    }

    /**
     * This about what it names where that is now in [type], or null when it is gone.
     */
    internal fun followed(type: FollowedType): Invocation<I>? = command.followed(input, type)?.let { copy(input = it) }

    /**
     * This as a step of the history, which finds what its undo left, whatever the user saw when asking for it. What it puts back
     * was there in [model], where its Blocks may not have followed the latest renames yet.
     */
    internal fun restoring(model: ProjectModel): Invocation<I> {
        val step = copy(isRestoring = true, asked = null, renameCount = model.wordHistory.renamed.size)
        return model.wordHistory.renamingGone()?.let(step::withNames)?.takeIf { it.input != input } ?: step
    }

    /**
     * This putting back Blocks that call the hand-written functions they called, whatever those are called now.
     */
    internal fun withWordsFollowed(model: ProjectModel) = model.wordHistory.renamingSince(renameCount)?.let(::withNames) ?: this

    internal fun withNames(transform: NameTransform) = copy(input = command.withNames(input, transform))

    internal suspend fun validateCall(context: CommandContext) = command.validateCall(context, input)

    internal suspend fun prepared(context: CommandContext) = copy(input = command.prepared(context, input))

    internal suspend fun apply(context: CommandContext) = if (isRestoring) command.restore(context, input) else command.apply(context, input)

    /**
     * What this deletes, if it is a delete ([DeletingCommand]).
     */
    @Suppress("UNCHECKED_CAST")
    public val deletedSubject: RelationSubject? get() = (command as? DeletingCommand<I>)?.subject(input)
}
