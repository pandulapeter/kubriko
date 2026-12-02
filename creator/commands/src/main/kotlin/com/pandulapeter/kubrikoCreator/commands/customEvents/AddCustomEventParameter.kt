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

import com.pandulapeter.kubrikoCreator.actors.CustomEvents
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object AddCustomEventParameter : WriteCommand<AddCustomEventParameter.Input> {
    override val name: String = "add_custom_event_parameter"
    override val description: String = "Adds a parameter to a custom Event: a value each Send gives it, which the Events receiving it read like a Property. " +
        "Sends giving it nothing give it its initialValue, so existing Sends keep working."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.BlockType(CustomEvents.EDITOR_NAME)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomEvent(input.customEvent)
        ?: context.validateCustomEventParameters(input.customEvent, context.requireCustomEvent(input.customEvent).parameters + input.parameter)

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.requireCustomEvent(input.customEvent).let { event ->
        val parameters = event.parameters.toMutableList().apply { add((input.index ?: size).coerceIn(0, size), input.parameter) }
        context.changeCustomEvent(event.copy(parameters = parameters))
    }

    @Serializable
    public data class Input(
        @Description("The custom Event's name.")
        @SerialName("customEvent") val customEvent: String,
        @Description("The parameter: a number, text, toggle, color, Actor type, sound, music, Scene, or key, named like a Property (but not like one of a receiving type's), with the initialValue Sends that leave it out give it.")
        @SerialName("parameter") val parameter: PropertyDefinition,
        @Description("Where it goes among the parameters, from 0. Last if left out.")
        @SerialName("index") val index: Int? = null,
    )
}
