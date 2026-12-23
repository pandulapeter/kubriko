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
import com.pandulapeter.kubrikoCreator.actors.withEventCustomEvent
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
public object SetEventCustomEvent : WriteCommand<SetEventCustomEvent.Input> {
    override val name: String = "set_event_custom_event"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, eventIndex = input.eventIndex)

    override fun validate(context: CommandContext, input: Input): Rejection? = validateRestoring(context, input) ?: run {
        val definition = context.requireType(input.actorType)
        val event = definition.events[input.eventIndex]
        validateEvent(event.copy(customEvent = input.customEvent), context.scopeOf(definition), otherCustomBlockNames = emptyList(), previousLocals = event.locals)
            ?: (definition as? ActorTypeDefinition)?.let { type ->
                val events = type.events.mapIndexed { index, other -> if (index == input.eventIndex) other.copy(customEvent = input.customEvent) else other }
                context.validateFamilyWith(listOf(type.copy(events = events)), type.name)
            }
    }

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateEvent(input.actorType, input.eventIndex)
        ?: Rejection(PlacementProblem.CUSTOM_EVENT_NOT_ALLOWED).takeUnless { context.requireType(input.actorType).events[input.eventIndex].type.isCustomEvent }

    override fun followed(input: Input, type: FollowedType): Input? = type.event(input.eventIndex)?.let { input.copy(actorType = type.now.name, eventIndex = it) }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingTypes {
        context.requireBlockTypes.put(context.requireType(input.actorType).withEventCustomEvent(input.eventIndex, input.customEvent))
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int,
        @SerialName("customEvent") val customEvent: String?,
    )
}
