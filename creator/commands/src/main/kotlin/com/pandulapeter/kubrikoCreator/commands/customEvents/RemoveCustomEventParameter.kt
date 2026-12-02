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
import com.pandulapeter.kubrikoCreator.actors.isOwnValueCheckedOrNamedInKotlin
import com.pandulapeter.kubrikoCreator.actors.receives
import com.pandulapeter.kubrikoCreator.actors.withCustomEventParameterRemoved
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object RemoveCustomEventParameter : WriteCommand<RemoveCustomEventParameter.Input> {
    override val name: String = "remove_custom_event_parameter"
    override val description: String = "Removes a parameter of a custom Event, and what every Send gives it. The Blocks of the Events receiving it that read it read its " +
        "initialValue instead, and those setting it go. Refused while an if Block or Kotlin of one of those Events uses it; change those first."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.BlockType(CustomEvents.EDITOR_NAME)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomEventParameter(input.customEvent, input.parameter)
        ?: context.receiversOf(input.customEvent)
            .firstOrNull { type -> type.events.any { it.receives(input.customEvent) && isOwnValueCheckedOrNamedInKotlin(it, input.parameter) } }
            ?.let { Rejection(CommandProblem.CUSTOM_EVENT_PARAMETER_STILL_CHECKED, input.parameter, it.name) }

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.requireCustomEvent(input.customEvent).let { event ->
        val removed = event.parameters.first { it.name == input.parameter }
        context.changeCustomEvent(event.copy(parameters = event.parameters - removed)) { it.withCustomEventParameterRemoved(input.customEvent, removed) }
    }

    @Serializable
    public data class Input(
        @Description("The custom Event's name.")
        @SerialName("customEvent") val customEvent: String,
        @Description("The parameter's name.")
        @SerialName("parameter") val parameter: String,
    )
}
