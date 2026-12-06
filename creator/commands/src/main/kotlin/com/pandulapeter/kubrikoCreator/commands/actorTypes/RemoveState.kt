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
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Takes a state out of the states an Actor type declares, with the Actor it carries, leaving whatever names it as it is:
 * what [DeleteState] does once it removed those, and what undoing [AddState] does.
 */
@OptIn(EditorMutation::class)
public object RemoveState : WriteCommand<RemoveState.Input> {
    override val name: String = "remove_state"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateStateDeclared(input.actorType, input.state)
        ?: validateCarryingFirstStates(context.actorTypesWith(listOf(removed(context, input))), input.actorType)

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateStateDeclared(input.actorType, input.state)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireActorType(input.actorType)
        val index = definition.states.indexOf(input.state)
        val carried = definition.carriedActors.firstOrNull { it.state == input.state }
        context.requireBlockTypes.put(removed(context, input))
        val adding = Invocation(AddState, AddState.Input(input.actorType, input.state, index))
        val carrying = carried?.let { Invocation(SetCarriedActor, SetCarriedActor.Input(input.actorType, it.state, it.name, it.actorType)) }
        return Applied(inverse = if (carrying == null) adding else Invocation(CompositeCommand, CompositeCommand.Input(listOf(adding, carrying))))
    }

    /**
     * The Actor type [input] names without the state, nor what it carries, which only means something with it.
     */
    internal fun removed(context: CommandContext, input: Input): ActorTypeDefinition = context.requireActorType(input.actorType).let { definition ->
        definition.copy(states = definition.states - input.state, carriedActors = definition.carriedActors.filter { it.state != input.state })
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("state") val state: String,
    )
}
