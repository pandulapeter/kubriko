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

import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object AddCustomEventParameter : WriteCommand<AddCustomEventParameter.Input> {
    override val name: String = "add_custom_event_parameter"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.CustomEvent(input.customEvent)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomEvent(input.customEvent)
        ?: context.requireCustomEvent(input.customEvent).parameters.let { context.validateCustomEventParameters(input.customEvent, it + input.parameter, previous = it) }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.requireCustomEvent(input.customEvent).let { event ->
        val parameters = event.parameters.toMutableList().apply { add((input.index ?: size).coerceIn(0, size), input.parameter) }
        context.changeCustomEvent(event.copy(parameters = parameters))
    }

    @Serializable
    public data class Input(
        @SerialName("customEvent") val customEvent: String,
        @SerialName("parameter") val parameter: PropertyDefinition,
        @SerialName("index") val index: Int? = null,
    )
}
