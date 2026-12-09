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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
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
import com.pandulapeter.kubrikoCreator.commands.ReplaceTypes
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.context.typesWithProject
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
            validateRenamed(input.oldName, input.newName) ?: StateNaming.validate(input.newName, states - input.oldName)?.let(::Rejection)
        }
    }

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> =
        setOfNotNull(target(context, input)) + renamedOf(context, input).map { (definition, _) -> CommandTarget.BlockType(definition.name) }

    /**
     * Since a Block of another type may name the new name already (a state its family doesn't have, which the health checks
     * report), the types are put back as they were rather than renamed back.
     */
    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val renamed = renamedOf(context, input)
        renamed.forEach { (_, definition) -> context.requireBlockTypes.put(definition) }
        return Applied(inverse = Invocation(ReplaceTypes, ReplaceTypes.Input(renamed.map { (previous, _) -> previous })))
    }

    /**
     * Each type the rename changes, as it is and as it becomes.
     */
    private fun renamedOf(context: CommandContext, input: Input): List<Pair<BlockTypeDefinition, BlockTypeDefinition>> {
        val family = context.actorTypeFamily()
        val members = family.familyOf(family.rootOf(input.actorType)).toSet()
        return context.typesWithProject().mapNotNull { definition ->
            val renamed = if (definition is ActorTypeDefinition && definition.name in members) {
                definition.withStateRenamed(input.oldName, input.newName, members)
            } else {
                definition.withOtherStateRenamed(input.oldName, input.newName, members)
            }
            if (renamed == definition) null else definition to renamed
        }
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
