/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.cast

import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateProperty
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.commands.scenes.validatePropertyName
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Gives a member of the cast its own value for a Property of its Actor type, or, without one, the type's again.
 */
@OptIn(EditorMutation::class)
public object SetCastMemberValue : WriteCommand<SetCastMemberValue.Input> {
    override val name: String = "set_cast_member_value"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.CastMember(input.member)

    override fun mergeKey(input: Input): Any? = if (input.isTyped && input.value != null) input.member to input.property else null

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCastMember(input.member) ?: run {
        val member = context.requireCastMember(input.member)
        val value = input.value
        if (value == null) {
            return@run validatePropertyName(input.property, member.values, member.name)
        }
        val properties = context.model.family.propertiesOf(member.actorType)
        validatePropertyName(input.property, properties, member.actorType) ?: when {
            value.name != input.property || value::class != properties.first { it.name == input.property }::class -> Rejection(CommandProblem.PROPERTY_VALUE_INVALID, input.property)
            else -> context.validateProperty(value, emptyList(), BlockTypeKind.ACTOR, replaced = member.values.firstOrNull { it.name == input.property })
        }
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val member = context.requireCastMember(input.member)
        val value = input.value
        val index = member.values.indexOfFirst { it.name == input.property }
        val values = when {
            value == null -> member.values.filter { it.name != input.property }
            index < 0 -> member.values + value
            else -> member.values.toMutableList().apply { set(index, value) }
        }
        return context.changeCastMember(member.copy(values = values))
    }

    /**
     * @param value The Property with the member's value as its starting one, or null for the member to have the type's.
     * @param isTyped Whether the change is typed, which merges with what was typed into the same field before it.
     */
    @Serializable
    public data class Input(
        @SerialName("member") val member: String,
        @SerialName("property") val property: String,
        @SerialName("value") val value: PropertyDefinition? = null,
        @Transient val isTyped: Boolean = true,
    )
}
