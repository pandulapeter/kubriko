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
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Gives an Actor type another parent, with the Properties a hand-written class needs it to have.
 */
@OptIn(EditorMutation::class)
public object SetParent : WriteCommand<SetParent.Input> {
    override val name: String = "set_parent"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateParentOf(input)
        ?: context.withNewParent(input)?.let { context.validateFamilyWith(listOf(it), it.name) }
        ?: context.validateKept(input)

    /**
     * Everything but what the new family doesn't agree on, which it didn't before the change undone either.
     */
    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateParentOf(input) ?: context.validateKept(input)

    private fun CommandContext.validateParentOf(input: Input): Rejection? = validateType(input.actorType) ?: input.parent?.let { parent ->
        val type = requireType(input.actorType)
        val relatives = if (type is ActorTypeDefinition) model.family.familyOf(type.name).map(::requireActorType) else listOf(type)
        model.validateNewParent(type.name, parent, relatives, sharedCustomBlockNames())
    }

    /**
     * What the change would take from the Blocks of the type and its relatives, or make run itself that doesn't already.
     */
    private fun CommandContext.validateKept(input: Input): Rejection? = withNewParent(input)?.let { type ->
        val actorTypes = actorTypesWith(listOf(type))
        (if (input.parent == null) null else validateNoRecursion(actorTypes + model.managerTypes)?.takeIf { it != validateNoRecursion(model.actorTypes + model.managerTypes) })
            ?: validateInteractionKept(actorTypes)
            ?: validateCarryingKept(listOf(type), type.name)
    }

    /**
     * The Actor type as the change leaves it, or null for a Manager type.
     */
    private fun CommandContext.withNewParent(input: Input): ActorTypeDefinition? = (requireType(input.actorType) as? ActorTypeDefinition)?.copy(parent = input.parent)

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(actorType = type.now.name)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        // Each is added as the user would add it, so the values Scenes kept for an earlier Property of its name are looked at, once
        // the parent before has no say in it.
        val additions = context.propertiesToAdd(input)
        if (additions.isNotEmpty()) return CompositeCommand.apply(context, CompositeCommand.Input(listOf(Invocation(SetParent, input.copy(parent = null))) + additions + Invocation(SetParent, input)))
        return context.keepingTypes { context.requireBlockTypes.put(context.requireType(input.actorType).withParent(input.parent)) }
    }

    /**
     * What gives the type the Properties its new parent needs, if that is a hand-written class.
     */
    private fun CommandContext.propertiesToAdd(input: Input) = requireType(input.actorType).let { type ->
        model.kotlinParentNamed(input.parent, type.kind)?.propertiesMissingFrom(type).orEmpty().map { Invocation(AddProperty, AddProperty.Input(type.name, it)) }
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("parent") val parent: String? = null,
    )
}
