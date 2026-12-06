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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.withOtherStateRenamed
import com.pandulapeter.kubrikoCreator.actors.withStateRenamed
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object RenameState : WriteCommand<RenameState.Input> {
    override val name: String = "rename_state"
    override val description: String = "Renames a state of an Actor type everywhere in its family, Kotlin Blocks included, and in the checks of it on the other Actor in every type."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorType(input.actorType) ?: run {
        val states = context.familyStatesOf(input.actorType)
        if (input.oldName !in states) {
            SimilarNames.rejection(LookupProblem.STATE_UNKNOWN, LookupProblem.STATE_UNKNOWN_SIMILAR, input.oldName, states, input.actorType, input.oldName)
        } else {
            StateNaming.validate(input.newName, states - input.oldName)?.let(::Rejection)
        }
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val family = context.actorTypeFamily()
        val members = family.familyOf(family.rootOf(input.actorType)).toSet()
        context.requireBlockTypes.types.value.forEach { definition ->
            val renamed = if (definition is ActorTypeDefinition && definition.name in members) {
                definition.withStateRenamed(input.oldName, input.newName, members)
            } else {
                definition.withOtherStateRenamed(input.oldName, input.newName, members)
            }
            if (renamed != definition) context.requireBlockTypes.put(renamed)
        }
        return Applied(inverse = Invocation(RenameState, input.copy(oldName = input.newName, newName = input.oldName)))
    }

    @Serializable
    public data class Input(
        @Description(Descriptions.TYPE_NAME)
        @SerialName("actorType") val actorType: String,
        @Description("The state's current name.")
        @SerialName("oldName") val oldName: String,
        @Description("The new name, like fleeing, unused in the family.")
        @SerialName("newName") val newName: String,
    )
}
