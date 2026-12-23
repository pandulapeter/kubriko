/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.DeletingCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.RestoreType
import com.pandulapeter.kubrikoCreator.commands.deleteWithUsages
import com.pandulapeter.kubrikoCreator.commands.inheritanceAfterDeleting
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@OptIn(EditorMutation::class)
public object DeleteActorType : DeletingCommand<DeleteActorType.Input> {
    override val name: String = "delete_actor_type"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun subject(input: Input): RelationSubject.Type = RelationSubject.Type(input.actorType)

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = context.targetsDeletedWithType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorType(input.actorType) ?: run {
        if (input.keepsUsages) {
            context.model.family.childrenOf(input.actorType).firstOrNull()?.let { Rejection(CommandProblem.ACTOR_TYPE_HAS_CHILDREN, input.actorType, it) }
        } else {
            context.validateDeletingActorTypes(listOf(subject(input)))
        }
    }

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(actorType = type.now.name)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        if (!input.keepsUsages) return context.deleteWithUsages(subject(input), Invocation(DeleteActorType, input.copy(keepsUsages = true)))
        val definition = context.requireActorType(input.actorType)
        val restoring = RestoreType.of(context, definition)
        return context.unchoosingGoneRoutines {
            context.requireBlockTypes.delete(input.actorType)
            context.withKotlinBodiesDeleted(definition, Applied(inverse = restoring))
        }
    }

    /**
     * @param keepsUsages Whether it deletes only the Actor type itself, leaving what refers to it: the last part of the delete, after
     *   [deleteWithUsages] cleaned that up, and what undoes its creation, which leaves what referred to it before as it was.
     */
    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @Transient val keepsUsages: Boolean = false,
    )
}

/**
 * Why the Actor types [subjects] can't be deleted together: one that stays can't be given what it inherits from them, or
 * needs the interacting one.
 */
internal fun CommandContext.validateDeletingActorTypes(subjects: List<RelationSubject.Type>): Rejection? {
    val inheritance = inheritanceAfterDeleting(subjects)
    inheritance.refused?.let { (parent, child) -> return Rejection(CommandProblem.PARENT_EVENT_NOT_COPIED, parent, child) }
    val names = subjects.mapTo(HashSet()) { it.name }
    return validateInteractionKept(inheritance.projectAfter.actorTypes.filter { it.name !in names })
}
