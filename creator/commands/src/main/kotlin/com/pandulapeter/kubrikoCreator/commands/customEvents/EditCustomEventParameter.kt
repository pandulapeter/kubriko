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
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.withCustomEventParameterRenamed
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
public object EditCustomEventParameter : WriteCommand<EditCustomEventParameter.Input> {
    override val name: String = "edit_custom_event_parameter"
    override val description: String = "Renames a parameter of a custom Event, or changes its initialValue. Renaming also updates the Blocks and Kotlin of the Events receiving it " +
        "that read it, and every Send giving it a value. Its kind can't change: remove it and add a new one instead."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.BlockType(CustomEvents.EDITOR_NAME)

    override fun mergeKey(input: Input): String = "$name:${input.customEvent}:${input.newParameter.name}"

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomEventParameter(input.customEvent, input.parameter) ?: run {
        val parameters = context.requireCustomEvent(input.customEvent).parameters
        if (PropertyKind.of(parameters.first { it.name == input.parameter }) != PropertyKind.of(input.newParameter)) {
            Rejection(CommandProblem.PROPERTY_KIND_CHANGED)
        } else {
            context.validateCustomEventParameters(input.customEvent, parameters.map { if (it.name == input.parameter) input.newParameter else it })
        }
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.requireCustomEvent(input.customEvent).let { event ->
        val newName = input.newParameter.name
        context.changeCustomEvent(event.copy(parameters = event.parameters.map { if (it.name == input.parameter) input.newParameter else it })) { type ->
            if (newName == input.parameter) type else type.withCustomEventParameterRenamed(input.customEvent, input.parameter, newName)
        }
    }

    @Serializable
    public data class Input(
        @Description("The custom Event's name.")
        @SerialName("customEvent") val customEvent: String,
        @Description("The parameter's current name.")
        @SerialName("parameter") val parameter: String,
        @Description("The parameter as it becomes, of the same kind: its new name and initialValue.")
        @SerialName("newParameter") val newParameter: PropertyDefinition,
    )
}
