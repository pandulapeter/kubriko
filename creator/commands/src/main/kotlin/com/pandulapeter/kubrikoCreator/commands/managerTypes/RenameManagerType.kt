/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.managerTypes

import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeNaming
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.isTypeNameTakenElsewhere
import com.pandulapeter.kubrikoCreator.commands.actorTypes.moveType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.renameType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.takenTypeNames
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateManagerType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateRestoredTypeName
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@OptIn(EditorMutation::class)
public object RenameManagerType : WriteCommand<RenameManagerType.Input> {
    override val name: String = "rename_manager_type"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(if (context.blockTypes?.managerType(input.newName) != null) input.newName else input.managerType)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = setOf(CommandTarget.BlockType(input.managerType), CommandTarget.BlockType(input.newName))

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateManagerType(input.managerType)
        ?: validateRenamed(input.managerType, input.newName)
        ?: BlockTypeNaming.validate(input.newName, context.takenTypeNames() - input.managerType, BlockTypeKind.MANAGER)?.let(::Rejection)

    /**
     * Gives the type back its name, which the user may have given it outside Kubriko Creator.
     */
    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateManagerType(input.managerType)
        ?: context.validateRestoredTypeName(input.newName, input.wasNewNameTakenElsewhere, renamed = input.managerType)

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(managerType = type.now.name)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.renameType(input.managerType, input.newName, movingBack(context, input))

    override suspend fun restore(context: CommandContext, input: Input): Applied {
        val movingBack = movingBack(context, input)
        context.moveType(input.managerType, input.newName)
        return Applied(inverse = movingBack)
    }

    /**
     * What undoes [input], about to be made.
     */
    private fun movingBack(context: CommandContext, input: Input) =
        Invocation(RenameManagerType, Input(managerType = input.newName, newName = input.managerType, wasNewNameTakenElsewhere = context.isTypeNameTakenElsewhere(input.managerType)))

    /**
     * @param wasNewNameTakenElsewhere Whether something besides the types had the name already when the type lost it, which then
     *   doesn't stop the type from getting it back.
     */
    @Serializable
    public data class Input(
        @SerialName("managerType") val managerType: String,
        @SerialName("newName") val newName: String,
        @Transient internal val wasNewNameTakenElsewhere: Boolean = false,
    )
}
