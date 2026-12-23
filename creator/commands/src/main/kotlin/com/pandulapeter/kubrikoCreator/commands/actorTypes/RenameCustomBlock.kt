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
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.withCustomBlockCallsRenamed
import com.pandulapeter.kubrikoCreator.actors.withCustomBlockDeclarationRenamed
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.FollowedPlaces
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.following
import com.pandulapeter.kubrikoCreator.commands.typesChangedBy
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object RenameCustomBlock : WriteCommand<RenameCustomBlock.Input> {
    override val name: String = "rename_custom_block"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomBlock(input.actorType, input.oldName) ?: run {
        // Through its owner, so a shared custom Block renamed through one of its callers is checked against every type.
        val owner = context.customBlockTarget(input.actorType, input.oldName).owner
        validateRenamed(input.oldName, input.newName) ?: CustomBlockNaming.validate(input.newName, context.familyCustomBlockNames(owner).filter { it != input.oldName })?.let(::Rejection)
    }

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(actorType = type.now.name)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val target = context.customBlockTarget(input.actorType, input.oldName)
        return context.undoneByFollowing(following(input.oldName, input.newName) { from, to -> placesCallingCustomBlock(target.owner, from, to) }) {
            context.changeCustomBlock(target, newName = input.newName) { type ->
                (if (type.name in target.declarers) type.withCustomBlockDeclarationRenamed(input.oldName, input.newName) else type)
                    .let { if (it.name in target.callerTypes) it.withCustomBlockCallsRenamed(target.callers, input.newName) else it }
            }
        }
    }

    /**
     * The types calling the custom Block of [owner] by the name [from], as they are once they call it [to], as it is called
     * now. A call reaching another custom Block called [from] is none of its.
     */
    private fun CommandContext.placesCallingCustomBlock(owner: String, from: String, to: String): FollowedPlaces {
        if (owner != ProjectCustomBlocks.TYPE_NAME && requireBlockTypes[owner] == null) return FollowedPlaces()
        val target = customBlockTarget(owner, to)
        val callers = target.callers.copy(name = from)
        val scopes by lazy { BlockScopes(this) }
        fun isAnother(type: BlockTypeDefinition) = scopes.of(if (callers.manager == null) type else requireType(owner)).customBlocks.any { it.name == from }
        return FollowedPlaces(
            types = typesChangedBy { type -> if (type.name in target.callerTypes) type.withCustomBlockCallsRenamed(callers, to).takeIf { it != type && !isAnother(type) } ?: type else type },
        )
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("oldName") val oldName: String,
        @SerialName("newName") val newName: String,
    )
}
