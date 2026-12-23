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
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.withEventState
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
 * Chooses the state an Event is about (a state starting or ending) or is limited to (any other Event that can be), or
 * none, for an Event running in every state.
 */
@OptIn(EditorMutation::class)
public object SetEventState : WriteCommand<SetEventState.Input> {
    override val name: String = "set_event_state"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, eventIndex = input.eventIndex)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateEvent(input.actorType, input.eventIndex) ?: run {
        val type = context.requireType(input.actorType).events[input.eventIndex].type
        when {
            !type.takesState -> Rejection(PlacementProblem.STATE_NOT_ALLOWED)
            input.state == null -> Rejection(PlacementProblem.STATE_MISSING).takeIf { type.isAboutState }
            else -> context.validateStateOf(input.actorType, input.state)
        } ?: context.requireType(input.actorType).let { definition ->
            validateOneRoutinePerState(definition.events[input.eventIndex].copy(state = input.state), definition.events.filterIndexed { index, _ -> index != input.eventIndex }, definition.name)
        } ?: (context.requireType(input.actorType) as? ActorTypeDefinition)?.let { context.validateCarryingKept(listOf(it.withEventState(input.eventIndex, input.state) as ActorTypeDefinition), input.actorType) }
    }

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateEvent(input.actorType, input.eventIndex)

    override fun followed(input: Input, type: FollowedType): Input? = type.event(input.eventIndex)?.let { input.copy(actorType = type.now.name, eventIndex = it) }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingTypes {
        context.requireBlockTypes.put(context.requireType(input.actorType).withEventState(input.eventIndex, input.state))
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int,
        @SerialName("state") val state: String? = null,
    )
}
