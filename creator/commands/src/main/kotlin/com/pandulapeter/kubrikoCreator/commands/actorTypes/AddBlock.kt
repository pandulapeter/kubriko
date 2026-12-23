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
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.withBlockInserted
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object AddBlock : WriteCommand<AddBlock.Input> {
    override val name: String = "add_block"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, input.eventIndex, blockIndex = input.index ?: context.blockTypes?.get(input.actorType)?.events?.getOrNull(input.eventIndex)?.blocks?.lastIndex)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateEvent(input.actorType, input.eventIndex)
        ?: context.requireType(input.actorType).let { type ->
            val blockIndex = blockIndexOf(type, input)
            val changed = type.withBlockInserted(input.eventIndex, blockIndex, input.block)
            validateBlocks(changed.events[input.eventIndex], listOf(blockIndex), context.scopeOf(type)) ?: validateWatchingKept(type, changed, context.scopeOf(type))
        }

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateEvent(input.actorType, input.eventIndex)

    override fun followed(input: Input, type: FollowedType): Input? = if (input.index == null) {
        type.event(input.eventIndex)?.let { input.copy(actorType = type.now.name, eventIndex = it) }
    } else {
        type.blockGap(input.eventIndex, input.index)?.let { input.copy(actorType = type.now.name, eventIndex = it.eventIndex, index = it.blockIndex) }
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingTypes {
        val definition = context.requireType(input.actorType)
        context.requireBlockTypes.put(definition.withBlockInserted(input.eventIndex, blockIndexOf(definition, input), input.block))
    }

    private fun blockIndexOf(definition: BlockTypeDefinition, input: Input) = definition.events[input.eventIndex].blocks.size.let { input.index?.coerceIn(0, it) ?: it }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int,
        @SerialName("block") val block: BlockDefinition,
        @SerialName("index") val index: Int? = null,
    )
}
