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
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Adds a state to an Actor type, named unlike every state of its family, or after none of them when no name is given.
 */
@OptIn(EditorMutation::class)
public object AddState : WriteCommand<AddState.Input> {
    override val name: String = "add_state"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorType(input.actorType)
        ?: input.name?.let { StateNaming.validate(it, context.familyStatesOf(input.actorType))?.let(::Rejection) }

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(actorType = type.now.name, index = input.index?.let { type.stateGap(it) ?: return null })

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireActorType(input.actorType)
        val name = input.name ?: StateNaming.freeName(StateNaming.DEFAULT_NAME, context.familyStatesOf(input.actorType))
        val index = input.index?.coerceIn(0, definition.states.size) ?: definition.states.size
        return context.keepingTypes { context.requireBlockTypes.put(definition.copy(states = definition.states.toMutableList().apply { add(index, name) })) }
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("name") val name: String? = null,
        @SerialName("index") val index: Int? = null,
    )
}
