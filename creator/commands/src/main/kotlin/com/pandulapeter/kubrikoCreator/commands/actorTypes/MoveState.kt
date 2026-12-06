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

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Moves one of the states an Actor type declares to another place among them, which decides the one its Actors start in.
 */
@OptIn(EditorMutation::class)
public object MoveState : WriteCommand<MoveState.Input> {
    override val name: String = "move_state"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateStateDeclared(input.actorType, input.state)
        ?: validateCarryingFirstStates(context.actorTypesWith(listOf(moved(context, input))), input.actorType)

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateStateDeclared(input.actorType, input.state)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val from = context.requireActorType(input.actorType).states.indexOf(input.state)
        context.requireBlockTypes.put(moved(context, input))
        return Applied(inverse = Invocation(MoveState, input.copy(index = from)))
    }

    private fun moved(context: CommandContext, input: Input) = context.requireActorType(input.actorType).let { definition ->
        definition.copy(states = (definition.states - input.state).toMutableList().apply { add(input.index.coerceIn(0, size), input.state) })
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("state") val state: String,
        @SerialName("index") val index: Int,
    )
}
