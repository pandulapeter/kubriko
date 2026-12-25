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

import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberNaming
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.takenTypeNames
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object CreateCastMember : WriteCommand<CreateCastMember.Input> {
    override val name: String = "create_cast_member"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.CastMember(input.name)

    override fun validate(context: CommandContext, input: Input): Rejection? = when (context.blockTypes) {
        null -> Rejection(CommandProblem.NO_ACTOR_TYPES)
        else -> CastMemberNaming.validate(input.name, context.takenTypeNames())?.let(::Rejection) ?: context.validateTypeOfCastMember(input.actorType)
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied =
        context.changeCastMember(CastMemberDefinition(name = input.name, actorType = input.actorType, title = input.title?.ifBlank { null }, description = input.description?.ifBlank { null }))

    @Serializable
    public data class Input(
        @SerialName("name") val name: String,
        @SerialName("actorType") val actorType: String,
        @SerialName("title") val title: String? = null,
        @SerialName("description") val description: String? = null,
    )
}
