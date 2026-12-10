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
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceTypes
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Makes a state of an Actor type's family carry an Actor of a type, called by a name, or, without a type, carry none. The
 * type of the family declaring the state keeps it, so every type of the family reads it the same way.
 */
@OptIn(EditorMutation::class)
public object SetCarriedActor : WriteCommand<SetCarriedActor.Input> {
    override val name: String = "set_carried_actor"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(declarerOf(context, input))

    override fun validate(context: CommandContext, input: Input): Rejection? = validateRestoring(context, input) ?: run {
        val carriedType = input.carriedActorType ?: return@run null
        StateNaming.validateCarriedName(input.name)?.let(::Rejection)
            ?: carriedType.takeIf { name -> context.requireBlockTypes.actorTypes.value.none { it.name == name } }?.let {
                missingActorType(it, context.requireBlockTypes.actorTypes.value.map { type -> type.name }, context.requireBlockTypes.managerTypes.value.map { type -> type.name })
            }
            ?: validateCarryingFirstStates(context.actorTypesWith(changed(context, input)), input.actorType)
    } ?: context.validateCarryingKept(changed(context, input), input.actorType)

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateActorType(input.actorType) ?: context.validateStateOf(input.actorType, input.state)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val changed = changed(context, input)
        val previous = changed.map { context.requireActorType(it.name) }
        context.requireBlockTypes.putAll(changed)
        if (previous.isEmpty()) return Applied(inverse = null, isUnchanged = true)
        return Applied(inverse = Invocation(ReplaceTypes, ReplaceTypes.Input(previous)))
    }

    /**
     * The types of the family whose carried Actors change: the declarer of the state taking the new one, and any other
     * saying what it carries no longer saying so.
     */
    private fun changed(context: CommandContext, input: Input): List<ActorTypeDefinition> {
        val family = context.actorTypeFamily()
        val declarer = declarerOf(context, input)
        return family.familyOf(family.rootOf(input.actorType)).map(context::requireActorType).mapNotNull { type ->
            val others = type.carriedActors.filter { it.state != input.state }
            val carried = if (type.name == declarer && input.carriedActorType != null) others + CarriedActor(input.state, input.name, input.carriedActorType) else others
            type.copy(carriedActors = carried).takeIf { it != type }
        }
    }

    /**
     * The topmost type of the family of [Input.actorType] declaring [Input.state].
     */
    private fun declarerOf(context: CommandContext, input: Input): String {
        val family = context.actorTypeFamily()
        return family.familyOf(family.rootOf(input.actorType)).firstOrNull { input.state in context.requireActorType(it).states } ?: input.actorType
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("state") val state: String,
        @SerialName("name") val name: String = CarriedActor.DEFAULT_NAME,
        @SerialName("carriedActorType") val carriedActorType: String? = null,
    )
}
