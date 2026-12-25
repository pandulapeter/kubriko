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
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSignature
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Whole sections of an Event's Blocks become a custom Block, which the Event calls where they were, in one undo step.
 */
@OptIn(EditorMutation::class)
public object TurnIntoBlock : WriteCommand<TurnIntoBlock.Input> {
    override val name: String = "turn_into_block"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, input.eventIndex, blockIndex = input.index)

    override fun validate(context: CommandContext, input: Input): Rejection? = validateRange(context, input) ?: (context.turningIntoBlock(input) as? BlockTurning.Refused)?.rejection

    private fun validateRange(context: CommandContext, input: Input): Rejection? = context.validateEvent(input.actorType, input.eventIndex) ?: run {
        val size = context.requireType(input.actorType).events[input.eventIndex].blocks.size
        when {
            input.count < 1 -> Rejection(CommandProblem.BLOCKS_NOTHING_TO_REPLACE)
            input.index !in 0 until size -> Rejection(LookupProblem.BLOCKS_NONE_TO_REMOVE, input.actorType, input.eventIndex.toString(), input.index.toString())
            input.count > size - input.index -> Rejection(
                LookupProblem.BLOCKS_COUNT_TOO_LARGE,
                input.actorType,
                input.eventIndex.toString(),
                (size - 1).toString(),
                input.index.toString(),
                (size - input.index).toString(),
            )
            else -> null
        }
    }

    /**
     * What it would do, for the editor to show before it is asked to.
     */
    public fun preview(context: CommandContext, input: Input): Preview = validateRange(context, input)?.let(::Preview) ?: when (val turning = context.turningIntoBlock(input)) {
        is BlockTurning.Refused -> Preview(turning.rejection)
        is BlockTurning.Ready -> Preview(rejection = null, turning.elsewhereCount, turning.customBlock, turning.call)
    }

    /**
     * The types whose custom Block Blocks of [actorType] can become, nearest first, or none where they can't become any.
     */
    public fun ownersFor(context: CommandContext, actorType: String): List<String> = context.model.ownersOfBlocksFrom(actorType)

    override fun followed(input: Input, type: FollowedType): Input? = type.blocks(input.eventIndex, input.index, input.count)?.let {
        input.copy(actorType = type.now.name, owner = input.owner?.takeIf { owner -> owner != input.actorType } ?: type.now.name, eventIndex = it.eventIndex, index = it.blockIndex)
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied = when (val turning = context.turningIntoBlock(input)) {
        is BlockTurning.Refused -> Applied.failed(turning.rejection)
        is BlockTurning.Ready -> context.keepingTypes { context.requireBlockTypes.putAll(turning.changed) }
    }

    /**
     * @param rejection Why it can't be done, or null if it can.
     * @param elsewhereCount How many times the same Blocks are found elsewhere.
     * @param customBlock The custom Block it would make, as its calls see it, or null if it can't be done.
     * @param call What would call it in place of the Blocks, or null if it can't be done.
     */
    public data class Preview(
        val rejection: Rejection?,
        val elsewhereCount: Int = 0,
        val customBlock: CustomBlockSignature? = null,
        val call: BlockDefinition.CallBlock? = null,
    )

    /**
     * @param customBlock What the custom Block is called.
     * @param owner The type it is one of, or null for [actorType].
     * @param parameters The names of the parameters taken instead of values of the Blocks, by the values' places
     *   ([com.pandulapeter.kubrikoCreator.actors.RunValue.index]).
     * @param replacesElsewhere Whether the same Blocks are replaced by a call wherever else one can be, too.
     */
    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int,
        @SerialName("index") val index: Int,
        @SerialName("count") val count: Int,
        @SerialName("customBlock") val customBlock: String,
        @SerialName("owner") val owner: String? = null,
        @SerialName("parameters") val parameters: Map<Int, String> = emptyMap(),
        @SerialName("replacesElsewhere") val replacesElsewhere: Boolean = false,
    )
}
