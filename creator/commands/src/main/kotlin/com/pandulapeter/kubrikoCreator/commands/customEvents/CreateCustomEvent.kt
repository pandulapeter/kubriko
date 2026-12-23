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
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object CreateCustomEvent : WriteCommand<CreateCustomEvent.Input> {
    override val name: String = "create_custom_event"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.CustomEvent(input.name)

    override fun validate(context: CommandContext, input: Input): Rejection? = when (val blockTypes = context.blockTypes) {
        null -> Rejection(CommandProblem.NO_ACTOR_TYPES)
        else -> CustomEventNaming.validate(input.name, blockTypes.takenNames)?.let(::Rejection) ?: context.validateCustomEventParameters(event = null, input.parameters)
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.changeCustomEvent(
        CustomEventDefinition(name = input.name, description = input.description?.ifBlank { null }, parameters = input.parameters, hasSender = input.hasSender),
    ).also { check(context.requireBlockTypes.customEvent(input.name) != null) }

    @Serializable
    public data class Input(
        @SerialName("name") val name: String,
        @SerialName("description") val description: String? = null,
        @SerialName("parameters") val parameters: List<PropertyDefinition> = emptyList(),
        @SerialName("hasSender") val hasSender: Boolean = false,
    )
}
