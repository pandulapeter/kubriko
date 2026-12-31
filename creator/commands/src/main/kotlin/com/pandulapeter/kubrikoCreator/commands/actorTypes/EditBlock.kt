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
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.NameTransform
import com.pandulapeter.kubrikoCreator.actors.blockKey
import com.pandulapeter.kubrikoCreator.actors.withBlockReplaced
import com.pandulapeter.kubrikoCreator.actors.withNames
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.FollowedEdit
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.changedFieldsOf
import com.pandulapeter.kubrikoCreator.commands.conversations.isSectionRenamed
import com.pandulapeter.kubrikoCreator.commands.conversations.withSectionFollowed
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * Changes a Block. A section of a conversation given another name takes the Blocks going to it along.
 */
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

    override fun followed(input: Input, type: FollowedType): Input? =
        type.block(input.eventIndex, input.blockIndex)?.let { place -> input.copy(actorType = type.now.name, eventIndex = place.eventIndex, blockIndex = place.blockIndex) }

    override fun edit(input: Input, found: Input, type: FollowedType): FollowedEdit<Input, *>? {
        val shown = type.shownBlock(input.eventIndex, input.blockIndex) ?: return null
        val now = type.now.events.getOrNull(found.eventIndex)?.blocks?.getOrNull(found.blockIndex) ?: return null
        return FollowedEdit(BlockDefinition.serializer(), type.now.blockKey(found.eventIndex, found.blockIndex), shown, input.block, now) { found.copy(block = it) }
    }

    override fun withNames(input: Input, transform: NameTransform): Input = input.copy(block = input.block.withNames(transform))

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireType(input.actorType)
        val previous = definition.events[input.eventIndex].blocks[input.blockIndex]
        val changed = definition.withBlockReplaced(input.eventIndex, input.blockIndex, input.block)
        val mergePart = changedFieldsOf(BlockDefinition.serializer(), previous, input.block)
        if (isSectionRenamed(previous, input.block)) return context.renameSection(changed, input, previous).copy(mergePart = mergePart)
        context.requireBlockTypes.put(changed)
        return Applied(inverse = Invocation(EditBlock, input.copy(block = previous)), mergePart = mergePart)
    }

    /**
     * Undone by putting everything back rather than by renaming the section again, which would take along a Block that went to the
     * new name before.
     */
    private suspend fun CommandContext.renameSection(changed: BlockTypeDefinition, input: Input, previous: BlockDefinition): Applied = keepingTypes {
        requireBlockTypes.put(changed.withSectionFollowed(input.eventIndex, oldName = (previous as ConversationBlock.Section).name, newName = (input.block as ConversationBlock.Section).name))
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
