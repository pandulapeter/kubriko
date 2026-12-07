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

import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.withBlockMoved
import com.pandulapeter.kubrikoCreator.actors.withBlocksMovedToEvent
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.validateIndex
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object MoveBlock : WriteCommand<MoveBlock.Input> {
    override val name: String = "move_block"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, input.targetEvent, input.targetIndex)

    override fun validate(context: CommandContext, input: Input): Rejection? = validateStructure(context, input)
        ?: (if (input.isBetweenEvents) validateBetweenEvents(context, input) else null)
        ?: context.requireType(input.actorType).let { type -> validateWatchingKept(type, movedIn(type, input), context.scopeOf(type)) }

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = validateStructure(context, input)

    private fun validateStructure(context: CommandContext, input: Input) = context.validateBlock(input.actorType, input.eventIndex, input.blockIndex)
        ?: context.validateEvent(input.actorType, input.targetEvent)
        ?: context.requireType(input.actorType).events[input.targetEvent].blocks.let { validateIndex(input.targetIndex, if (input.isBetweenEvents) it.size else it.lastIndex) }

    private fun validateBetweenEvents(context: CommandContext, input: Input): Rejection? {
        val definition = context.requireType(input.actorType)
        val blocks = definition.events[input.eventIndex].blocks
        val target = definition.events[input.targetEvent]
        val moving = BlockNesting.movingBetweenEvents(blocks, input.blockIndex) ?: return Rejection(CommandProblem.BLOCK_SECTION_MARKER_BETWEEN_EVENTS)
        if (moving.isUnendedSection && input.targetIndex != target.blocks.size) return Rejection(CommandProblem.BLOCK_SECTION_UNENDED_NOT_LAST)
        val moved = definition.withBlocksMovedToEvent(input.eventIndex, moving.indexes, input.targetEvent, input.targetIndex).events[input.targetEvent]
        return validateBlocks(moved, input.targetIndex until input.targetIndex + moving.indexes.count(), context.scopeOf(definition))
    }

    /**
     * [definition] with the move done, which [validate] has to have accepted.
     */
    private fun movedIn(definition: BlockTypeDefinition, input: Input) = if (input.isBetweenEvents) {
        val moving = checkNotNull(BlockNesting.movingBetweenEvents(definition.events[input.eventIndex].blocks, input.blockIndex))
        definition.withBlocksMovedToEvent(input.eventIndex, moving.indexes, input.targetEvent, input.targetIndex)
    } else {
        definition.withBlockMoved(input.eventIndex, input.blockIndex, input.targetIndex)
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        context.requireBlockTypes.put(movedIn(context.requireType(input.actorType), input))
        val inverse = Input(input.actorType, input.targetEvent, input.targetIndex, input.blockIndex, targetEventIndex = input.eventIndex.takeIf { input.isBetweenEvents })
        return Applied(inverse = Invocation(MoveBlock, inverse))
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int,
        @SerialName("blockIndex") val blockIndex: Int,
        @SerialName("targetIndex") val targetIndex: Int,
        @SerialName("targetEventIndex") val targetEventIndex: Int? = null,
    ) {
        internal val targetEvent get() = targetEventIndex ?: eventIndex
        internal val isBetweenEvents get() = targetEvent != eventIndex
    }
}
