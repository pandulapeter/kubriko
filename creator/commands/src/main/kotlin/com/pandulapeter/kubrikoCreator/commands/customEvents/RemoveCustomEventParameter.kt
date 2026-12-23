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
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object RemoveCustomEventParameter : WriteCommand<RemoveCustomEventParameter.Input> {
    override val name: String = "remove_custom_event_parameter"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.CustomEvent(input.customEvent)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomEventParameter(input.customEvent, input.parameter)
        ?: context.receiversOf(input.customEvent)
            .firstOrNull { type -> type.events.any { it.receives(input.customEvent) && isOwnValueCheckedOrNamedInKotlin(it, input.parameter) } }
            ?.let { Rejection(CommandProblem.CUSTOM_EVENT_PARAMETER_STILL_CHECKED, input.parameter, it.name) }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.requireCustomEvent(input.customEvent).let { event ->
        val removed = event.parameters.first { it.name == input.parameter }
        context.changeCustomEvent(event.copy(parameters = event.parameters - removed)) { it.withCustomEventParameterRemoved(input.customEvent, removed) }
    }

    @Serializable
    public data class Input(
        @SerialName("customEvent") val customEvent: String,
        @SerialName("parameter") val parameter: String,
    )
}
