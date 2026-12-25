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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.withStateRenamed
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.FollowedPlaces
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.following
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.typesChangedBy
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object RenameState : WriteCommand<RenameState.Input> {
    override val name: String = "rename_state"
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

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(actorType = type.now.name)

    override fun retainedBytes(input: Input): Long = 0

    /**
     * Since a Block of another type may name the new name already (a state its family doesn't have, which the health checks
     * report), the types are put back as they were rather than renamed back.
     */
    override suspend fun apply(context: CommandContext, input: Input): Applied =
        context.undoneByFollowing(following(input.oldName, input.newName) { from, to -> placesNamingState(input.actorType, from, to) }) {
            context.keepingTypes { renamedOf(context, input).forEach { (_, definition) -> context.requireBlockTypes.put(definition) } }
        }

    private fun CommandContext.placesNamingState(actorType: String, from: String, to: String): FollowedPlaces {
        if (requireBlockTypes.actorType(actorType) == null || from in familyStatesOf(actorType)) return FollowedPlaces()
        val family = model.family
        val members = family.familyOf(family.rootOf(actorType)).toSet()
        return FollowedPlaces(types = typesChangedBy { it.withStateRenamed(from, to, members, family.namesOfActorsOf(members)) })
    }

    /**
     * Each type the rename changes, as it is and as it becomes.
     */
    private fun renamedOf(context: CommandContext, input: Input): List<Pair<BlockTypeDefinition, BlockTypeDefinition>> {
        val family = context.model.family
        val members = family.familyOf(family.rootOf(input.actorType)).toSet()
        return context.model.typesWithProjectBlocks.mapNotNull { definition ->
            val renamed = definition.withStateRenamed(input.oldName, input.newName, members, family.namesOfActorsOf(members))
            if (renamed == definition) null else definition to renamed
        }
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("oldName") val oldName: String,
        @SerialName("newName") val newName: String,
    )
}
