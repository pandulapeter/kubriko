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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.withBlockInserted
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object AddBlock : WriteCommand<AddBlock.Input> {
    override val name: String = "add_block"
    override val description: String = "Adds a Block to an Event of a block-built Actor type or Manager type. Some Blocks are only allowed in some Events; the Block catalog says which."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, input.eventIndex, blockIndex = input.index ?: context.blockTypes?.get(input.actorType)?.events?.getOrNull(input.eventIndex)?.blocks?.lastIndex)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateEvent(input.actorType, input.eventIndex)
        ?: context.requireType(input.actorType).let { type ->
            val blockIndex = blockIndexOf(type, input)
            validateBlocks(type.withBlockInserted(input.eventIndex, blockIndex, input.block).events[input.eventIndex], listOf(blockIndex), context.scopeOf(type))
        }

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateEvent(input.actorType, input.eventIndex)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireType(input.actorType)
        val blockIndex = blockIndexOf(definition, input)
        context.requireBlockTypes.put(definition.withBlockInserted(input.eventIndex, blockIndex, input.block))
        return Applied(inverse = Invocation(RemoveBlock, RemoveBlock.Input(input.actorType, input.eventIndex, blockIndex)))
    }

    private fun blockIndexOf(definition: BlockTypeDefinition, input: Input) = definition.events[input.eventIndex].blocks.size.let { input.index?.coerceIn(0, it) ?: it }

    @Serializable
    public data class Input(
        @Description(Descriptions.TYPE_NAME)
        @SerialName("actorType") val actorType: String,
        @Description(Descriptions.EVENT_INDEX)
        @SerialName("eventIndex") val eventIndex: Int,
        @Description("The Block to add.")
        @SerialName("block") val block: BlockDefinition,
        @Description("Where the Block goes in the Event, starting from 0. Last if left out.")
        @SerialName("index") val index: Int? = null,
    )
}
