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
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Takes a state out of the states an Actor type declares, leaving whatever names it as it is: what [DeleteState] does
 * once it removed those, and what undoing [AddState] does.
 */
@OptIn(EditorMutation::class)
public object RemoveState : WriteCommand<RemoveState.Input> {
    override val name: String = "remove_state"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorType(input.actorType) ?: context.requireActorType(input.actorType).states.let { states ->
        if (input.state in states) null else SimilarNames.rejection(LookupProblem.STATE_UNKNOWN, LookupProblem.STATE_UNKNOWN_SIMILAR, input.state, states, input.actorType, input.state)
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireActorType(input.actorType)
        val index = definition.states.indexOf(input.state)
        context.requireBlockTypes.put(definition.copy(states = definition.states - input.state))
        return Applied(inverse = Invocation(AddState, AddState.Input(input.actorType, input.state, index)))
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("state") val state: String,
    )
}
