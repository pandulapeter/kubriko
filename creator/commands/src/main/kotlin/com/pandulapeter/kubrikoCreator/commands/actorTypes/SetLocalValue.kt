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

import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.eventKey
import com.pandulapeter.kubrikoCreator.actors.isOwnValueCheckedOrNamedInKotlin
import com.pandulapeter.kubrikoCreator.actors.withLocalValueInserted
import com.pandulapeter.kubrikoCreator.actors.withLocalValueRemoved
import com.pandulapeter.kubrikoCreator.actors.withLocalValueReplaced
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.FollowedEdit
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceTypes
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@OptIn(EditorMutation::class)
public object SetLocalValue : WriteCommand<SetLocalValue.Input> {
    override val name: String = "set_local_value"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, eventIndex = input.eventIndex)

    override fun mergeKey(input: Input): Any? = if (input.isTyped && input.value != null && input.value.name == input.local) Triple(input.actorType, input.eventIndex, input.local) else null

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

    override fun followed(input: Input, type: FollowedType): Input? {
        val eventIndex = type.event(input.eventIndex) ?: return null
        return input.copy(actorType = type.now.name, eventIndex = eventIndex, index = input.index?.let { type.localGap(input.eventIndex, it) ?: return null })
    }

    override fun edit(input: Input, found: Input, type: FollowedType): FollowedEdit<Input, *>? {
        if (input.local == null || input.value == null) return null
        val shown = type.shownLocal(input.eventIndex, input.local) ?: return null
        val now = type.now.events.getOrNull(found.eventIndex)?.locals?.firstOrNull { it.name == input.local } ?: return null
        return FollowedEdit(PropertyDefinition.serializer(), key = type.now.eventKey(found.eventIndex)?.let { it to input.local }, shown, input.value, now) { found.copy(value = it) }
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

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

    /**
     * @param isTyped Whether the change is typed, which merges with what was typed into the same field before it, unlike a
     *   choice, each of which is a step; the editor says which, and the AI's edits count as typed.
     */
    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int,
        @SerialName("local") val local: String? = null,
        @SerialName("value") val value: PropertyDefinition? = null,
        @SerialName("index") val index: Int? = null,
        @Transient val isTyped: Boolean = true,
    )
}
