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
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.withBlockReplaced
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.changedFieldsOf
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.commands.withChangesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@OptIn(EditorMutation::class)
public object EditBlock : WriteCommand<EditBlock.Input> {
    override val name: String = "edit_block"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, input.eventIndex, input.blockIndex)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateBlock(input.actorType, input.eventIndex, input.blockIndex)
        ?: context.requireType(input.actorType).let { type ->
            val scope = context.scopeOf(type)
            val block = input.block.withoutLostNewActorValues(type.events[input.eventIndex].blocks[input.blockIndex], scope)
            validateBlocks(type.withBlockReplaced(input.eventIndex, input.blockIndex, block).events[input.eventIndex], listOf(input.blockIndex), scope)
        }

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateBlock(input.actorType, input.eventIndex, input.blockIndex)

    /**
     * What was changed in the Block shown goes onto the Block as it is now, unless that is one of another kind.
     */
    override fun followed(input: Input, type: FollowedType): Input? {
        val place = type.block(input.eventIndex, input.blockIndex) ?: return null
        val shown = type.shownBlock(input.eventIndex, input.blockIndex) ?: return null
        val now = type.now.events[place.eventIndex].blocks.getOrNull(place.blockIndex) ?: return null
        val block = withChangesOf(BlockDefinition.serializer(), shown, input.block, now, type.isChangedByOthers) ?: return null
        return input.copy(actorType = type.now.name, eventIndex = place.eventIndex, blockIndex = place.blockIndex, block = block)
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireType(input.actorType)
        val previous = definition.events[input.eventIndex].blocks[input.blockIndex]
        context.requireBlockTypes.put(definition.withBlockReplaced(input.eventIndex, input.blockIndex, input.block))
        return Applied(inverse = Invocation(EditBlock, input.copy(block = previous)), mergePart = changedFieldsOf(BlockDefinition.serializer(), previous, input.block))
    }

    override fun mergeKey(input: Input): Any? = if (input.isTyped) Triple(input.actorType, input.eventIndex, input.blockIndex) else null

    /**
     * @param isTyped Whether the change is typed, which merges with what was typed into the same fields of the Block before
     *   it, unlike a choice, each of which is a step; the type editor says which, and the AI's edits count as typed.
     */
    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int,
        @SerialName("blockIndex") val blockIndex: Int,
        @SerialName("block") val block: BlockDefinition,
        @Transient val isTyped: Boolean = true,
    )
}
