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

    override fun validate(context: CommandContext, input: Input): Rejection? = validateRestoring(context, input)
        ?: (context.requireType(input.actorType) as? ActorTypeDefinition)?.let { context.validateNothingHiddenBy(listOf(it.copy(parent = input.parent)), it.name) }

    /**
     * Everything but a Property the new family would hide, which a file edited by hand may have had before the change undone.
     */
    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateType(input.actorType) ?: input.parent?.let { parent ->
        val type = context.requireType(input.actorType)
        if (type !is ActorTypeDefinition) return@let context.model.validateNewParent(type.name, parent, listOf(type), context.sharedCustomBlockNames())
        val family = context.model.family.familyOf(input.actorType)
        context.model.validateNewParent(input.actorType, parent, family.map(context::requireActorType), context.sharedCustomBlockNames())
            ?: context.model.actorTypes.map { if (it.name == input.actorType) it.copy(parent = parent) else it }.let { actorTypes ->
                validateFamilyCustomBlocks(ActorTypeFamily(actorTypes), parent) ?: validateFamilyStates(actorTypes, input.actorType) ?: validateCarryingFirstStates(actorTypes, input.actorType) ?: validateNoRecursion(actorTypes + context.model.managerTypes)
            }
    } ?: (context.requireType(input.actorType) as? ActorTypeDefinition)?.takeIf { input.parent == null }?.let { type ->
        validateCarryingFirstStates(context.actorTypesWith(listOf(type.copy(parent = null))), input.actorType)
    } ?: (context.requireType(input.actorType) as? ActorTypeDefinition)?.let { type ->
        context.validateInteractionKept(context.actorTypesWith(listOf(type.copy(parent = input.parent))))
            ?: context.validateCarryingKept(listOf(type.copy(parent = input.parent)), input.actorType)
    }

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
