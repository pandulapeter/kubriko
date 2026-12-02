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

import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.withEventCustomEvent
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object SetEventCustomEvent : WriteCommand<SetEventCustomEvent.Input> {
    override val name: String = "set_event_custom_event"
    override val description: String = "Sets the custom Event a customEvent Event receives. Refused while its Blocks use what the new one doesn't have (a parameter, or the sender as other)."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, eventIndex = input.eventIndex)

    override fun validate(context: CommandContext, input: Input): Rejection? = validateRestoring(context, input) ?: run {
        val definition = context.requireType(input.actorType)
        validateEvent(definition.events[input.eventIndex].copy(customEvent = input.customEvent), context.scopeOf(definition), otherCustomBlockNames = emptyList())
    }

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateEvent(input.actorType, input.eventIndex)
        ?: Rejection(PlacementProblem.CUSTOM_EVENT_NOT_ALLOWED).takeUnless { context.requireType(input.actorType).events[input.eventIndex].type.isCustomEvent }

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireType(input.actorType)
        val previous = definition.events[input.eventIndex].customEvent
        context.requireBlockTypes.put(definition.withEventCustomEvent(input.eventIndex, input.customEvent))
        return Applied(inverse = Invocation(SetEventCustomEvent, input.copy(customEvent = previous)))
    }

    @Serializable
    public data class Input(
        @Description(Descriptions.TYPE_NAME)
        @SerialName("actorType") val actorType: String,
        @Description(Descriptions.EVENT_INDEX)
        @SerialName("eventIndex") val eventIndex: Int,
        @Description("The name of the custom Event, or null for none, which makes the Event never happen.")
        @SerialName("customEvent") val customEvent: String?,
    )
}
