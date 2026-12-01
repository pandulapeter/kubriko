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

import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.isOwnValueCheckedOrNamedInKotlin
import com.pandulapeter.kubrikoCreator.actors.withLocalValueInserted
import com.pandulapeter.kubrikoCreator.actors.withLocalValueRemoved
import com.pandulapeter.kubrikoCreator.actors.withLocalValueReplaced
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceTypes
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object SetLocalValue : WriteCommand<SetLocalValue.Input> {
    override val name: String = "set_local_value"
    override val description: String = "Adds, changes, or removes a local value of an Event: a number, text, or toggle only its Blocks use, like a Property, " +
        "back at its initialValue each time the Event runs. Renames reach its Blocks and Kotlin; removing it is refused while an if Block or Kotlin uses it."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, eventIndex = input.eventIndex)

    override fun mergeKey(input: Input): String = "$name:${input.actorType}:${input.eventIndex}:${input.local ?: input.value?.name}:${input.value == null}"

    override fun validate(context: CommandContext, input: Input): Rejection? = when {
        input.local == null && input.value == null -> Rejection(CommandProblem.LOCAL_NOTHING_TO_SET)
        input.local == null -> context.validateEvent(input.actorType, input.eventIndex)
            ?: context.validateLocalValuesOf(input.actorType, input.eventIndex, context.localsOf(input) + checkNotNull(input.value))
        else -> context.validateLocalValue(input.actorType, input.eventIndex, input.local) ?: when {
            input.value == null -> Rejection(CommandProblem.LOCAL_STILL_CHECKED, input.local)
                .takeIf { isOwnValueCheckedOrNamedInKotlin(context.requireType(input.actorType).events[input.eventIndex], input.local) }
            PropertyKind.of(context.localsOf(input).first { it.name == input.local }) != PropertyKind.of(input.value) -> Rejection(CommandProblem.PROPERTY_KIND_CHANGED)
            else -> context.validateLocalValuesOf(input.actorType, input.eventIndex, context.localsOf(input).map { if (it.name == input.local) input.value else it })
        }
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireType(input.actorType)
        val changed = when {
            input.local == null -> definition.withLocalValueInserted(input.eventIndex, input.index ?: context.localsOf(input).size, checkNotNull(input.value))
            input.value == null -> definition.withLocalValueRemoved(input.eventIndex, input.local)
            else -> definition.withLocalValueReplaced(input.eventIndex, input.local, input.value)
        }
        return ReplaceTypes.apply(context, ReplaceTypes.Input(listOf(changed)))
    }

    private fun CommandContext.localsOf(input: Input) = requireType(input.actorType).events[input.eventIndex].locals

    @Serializable
    public data class Input(
        @Description(Descriptions.TYPE_NAME)
        @SerialName("actorType") val actorType: String,
        @Description("The index of the Event, starting from 0.")
        @SerialName("eventIndex") val eventIndex: Int,
        @Description("The name of the local value to change or remove; left out to add one.")
        @SerialName("local") val local: String? = null,
        @Description("The local value as it becomes (a number, text, or toggle, not named like a Property, keeping its kind); left out to remove it.")
        @SerialName("value") val value: PropertyDefinition? = null,
        @Description("Where an added one goes, from 0; last if left out.")
        @SerialName("index") val index: Int? = null,
    )
}
