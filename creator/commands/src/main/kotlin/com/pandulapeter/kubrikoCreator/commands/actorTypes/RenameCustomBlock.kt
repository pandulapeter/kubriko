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

import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.withCustomBlockCallsRenamed
import com.pandulapeter.kubrikoCreator.actors.withCustomBlockDeclarationRenamed
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object RenameCustomBlock : WriteCommand<RenameCustomBlock.Input> {
    override val name: String = "rename_custom_block"
    override val description: String = "Renames a custom Block of a block-built Actor type or Manager type, with every callBlock Block calling it and the Kotlin calling its function. " +
        "In an Actor type's family it is renamed in every type declaring or replacing it."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomBlock(input.actorType, input.oldName) ?: run {
        val target = context.customBlockTarget(input.actorType, input.oldName)
        val taken = target.declarers.flatMap { declarer -> context.requireType(declarer).customBlocks.mapNotNull { it.name } }.filter { it != input.oldName }
        CustomBlockNaming.validate(input.newName, taken)?.let(::Rejection)
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val target = context.customBlockTarget(input.actorType, input.oldName)
        return context.changeCustomBlock(target) { type ->
            (if (type.name in target.declarers) type.withCustomBlockDeclarationRenamed(input.oldName, input.newName) else type)
                .let { if (it.name in target.callerTypes) it.withCustomBlockCallsRenamed(target.callers, input.newName) else it }
        }
    }

    @Serializable
    public data class Input(
        @Description(Descriptions.TYPE_NAME)
        @SerialName("actorType") val actorType: String,
        @Description("The custom Block's current name.")
        @SerialName("oldName") val oldName: String,
        @Description("Its new name, like explode: a lowercase letter, then letters and digits.")
        @SerialName("newName") val newName: String,
    )
}
