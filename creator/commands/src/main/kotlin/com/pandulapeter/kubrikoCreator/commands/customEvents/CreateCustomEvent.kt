/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.customEvents

import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventNaming
import com.pandulapeter.kubrikoCreator.actors.CustomEvents
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object CreateCustomEvent : WriteCommand<CreateCustomEvent.Input> {
    override val name: String = "create_custom_event"
    override val description: String = "Creates a custom Event: a message of the game's own (like Hit or LevelUp) that sendEvent Blocks send, to every Actor and Manager type " +
        "with a customEvent Event receiving it, to the Actors of one type, to the other Actor, or to the Actor itself; and the receivers run their Blocks at once, " +
        "reading its parameters like Properties. It is shared by every type, so one type tells others something happened without knowing who reacts."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.BlockType(CustomEvents.EDITOR_NAME)

    override fun validate(context: CommandContext, input: Input): Rejection? = when (val blockTypes = context.blockTypes) {
        null -> Rejection(CommandProblem.NO_ACTOR_TYPES)
        else -> CustomEventNaming.validate(input.name, blockTypes.takenNames)?.let(::Rejection) ?: context.validateCustomEventParameters(event = null, input.parameters)
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.changeCustomEvent(
        CustomEventDefinition(name = input.name, description = input.description?.ifBlank { null }, parameters = input.parameters, hasSender = input.hasSender),
    ).also { check(context.requireBlockTypes.customEvent(input.name) != null) }

    @Serializable
    public data class Input(
        @Description("Its name, like an Actor type's: an uppercase letter, then letters and digits, like Hit or LevelUp. Not one a type or another custom Event has.")
        @SerialName("name") val name: String,
        @Description("What it means, in one short line.")
        @SerialName("description") val description: String? = null,
        @Description("Its parameters (number, text, toggle, color, actorType, sound, music, scene, or key), which the Events receiving it read like Properties; a Send leaving one out gives its initialValue.")
        @SerialName("parameters") val parameters: List<PropertyDefinition> = emptyList(),
        @Description("Whether it tells who sent it: the Events receiving it reach the sending Actor as other (to send it back, for example). Only Actor types can send one that does.")
        @SerialName("hasSender") val hasSender: Boolean = false,
    )
}
