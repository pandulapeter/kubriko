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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.withoutParent
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.DeletingCommand
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceTypes
import com.pandulapeter.kubrikoCreator.commands.deleteWithUsages
import com.pandulapeter.kubrikoCreator.commands.inheritanceAfterDeleting
import com.pandulapeter.kubrikoCreator.commands.withUsagesFirst
import com.pandulapeter.kubrikoCreator.context.RelationKind
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.Usage
import com.pandulapeter.kubrikoCreator.context.UsageEffect
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.context.receivableEvents
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@OptIn(EditorMutation::class)
public object DeleteActorType : DeletingCommand<DeleteActorType.Input> {
    override val name: String = "delete_actor_type"
    override val description: String = "Deletes a block-built Actor type, copying what its children inherit into them. " + Descriptions.DELETE_CLEANUP
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun subject(input: Input): RelationSubject = RelationSubject.Type(input.actorType)

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorType(input.actorType) ?: run {
        if (input.keepsUsages) {
            ActorTypeFamily(context.requireBlockTypes.actorTypes.value).childrenOf(input.actorType).firstOrNull()?.let { Rejection(CommandProblem.ACTOR_TYPE_HAS_CHILDREN, input.actorType, it) }
        } else {
            context.inheritanceAfterDeleting(listOf(subject(input))).refused?.let { (parent, child) -> Rejection(CommandProblem.PARENT_EVENT_NOT_COPIED, parent, child) }
                ?: context.validateInteractionKept(context.actorTypesWithout(input.actorType))
        }
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        if (!input.keepsUsages) {
            val family = ActorTypeFamily(context.requireBlockTypes.actorTypes.value)
            val children = family.childrenOf(input.actorType).mapNotNull { family.withoutParent(it, context.receivableEvents()) }
            return if (children.isEmpty()) {
                context.deleteWithUsages(subject(input), Invocation(DeleteActorType, input.copy(keepsUsages = true)))
            } else {
                CompositeCommand.apply(context, CompositeCommand.Input(listOf(Invocation(ReplaceTypes, ReplaceTypes.Input(children)), Invocation(DeleteActorType, input))))
                    .withUsagesFirst(children.map { Usage(UsagePlace.InModel(RelationPlace.Type(it.name)), RelationKind.INHERITS_FROM, subject(input), UsageEffect.INHERITED_COPIED) })
            }
        }
        val definition = context.requireActorType(input.actorType)
        return context.unchoosingGoneRoutines {
            context.requireBlockTypes.delete(input.actorType)
            context.withKotlinBodiesDeleted(definition, Applied(inverse = Invocation(CreateActorType, definition)))
        }
    }

    /**
     * @param keepsUsages Whether it deletes only the Actor type itself, leaving what refers to it: the last part of the delete, after
     *   [deleteWithUsages] cleaned that up, and what undoes its creation, which leaves what referred to it before as it was.
     */
    @Serializable
    public data class Input(
        @Description("The name of the Actor type to delete.")
        @SerialName("actorType") val actorType: String,
        @Transient val keepsUsages: Boolean = false,
    )
}

/**
 * The Actor types as deleting [name] would leave them, its children given what it gave them.
 */
private fun CommandContext.actorTypesWithout(name: String): List<ActorTypeDefinition> {
    val family = actorTypeFamily()
    val children = family.childrenOf(name).mapNotNull { family.withoutParent(it, receivableEvents()) }.associateBy { it.name }
    return requireBlockTypes.actorTypes.value.filter { it.name != name }.map { children[it.name] ?: it }
}
