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
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.withEventOtherActorType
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

@OptIn(EditorMutation::class)
public object SetEventOtherActorType : WriteCommand<SetEventOtherActorType.Input> {
    override val name: String = "set_event_other_actor_type"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, eventIndex = input.eventIndex)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateEvent(input.actorType, input.eventIndex) ?: when {
        !takesOne(context, input) -> Rejection(PlacementProblem.OTHER_ACTOR_TYPE_NOT_ALLOWED)
        else -> input.otherActorType?.let(context::validateActorType)
    }

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateEvent(input.actorType, input.eventIndex)
        ?: if (!takesOne(context, input)) Rejection(PlacementProblem.OTHER_ACTOR_TYPE_NOT_ALLOWED) else null

    /**
     * Whether the Event has one of its own to choose: a custom Block's is its whole family's ([SetCustomBlockDetails]).
     */
    private fun takesOne(context: CommandContext, input: Input) = context.requireType(input.actorType).events[input.eventIndex].type.let { it.takesActorType && !it.isCustomBlock }

    override fun followed(input: Input, type: FollowedType): Input? = type.event(input.eventIndex)?.let { input.copy(actorType = type.now.name, eventIndex = it) }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingTypes {
        context.requireBlockTypes.put(context.requireType(input.actorType).withEventOtherActorType(input.eventIndex, input.otherActorType))
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int,
        @SerialName("otherActorType") val otherActorType: String?,
    )
}
