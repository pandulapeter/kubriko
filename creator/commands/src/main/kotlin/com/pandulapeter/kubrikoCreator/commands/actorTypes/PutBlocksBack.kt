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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CallInlining
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.call
import com.pandulapeter.kubrikoCreator.actors.withBlocksOfCall
import com.pandulapeter.kubrikoCreator.actors.withEventRemoved
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.kotlinUsagesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What undoes [TurnIntoBlock] long after it: the Blocks of a custom Block take the place of a call of it, or of every one, after
 * which nothing needs the custom Block, and it goes too.
 */
@OptIn(EditorMutation::class)
public object PutBlocksBack : WriteCommand<PutBlocksBack.Input> {
    override val name: String = "put_blocks_back"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, input.eventIndex, blockIndex = input.blockIndex)

    override fun validate(context: CommandContext, input: Input): Rejection? =
        context.validateBlock(input.actorType, input.eventIndex, input.blockIndex) ?: (context.puttingBack(input) as? PuttingBack.Refused)?.rejection

    override fun followed(input: Input, type: FollowedType): Input? =
        type.block(input.eventIndex, input.blockIndex)?.let { input.copy(actorType = type.now.name, eventIndex = it.eventIndex, blockIndex = it.blockIndex) }

    override fun retainedBytes(input: Input): Long = 0

    /**
     * How many calls the Blocks would take the place of if they were put back everywhere, for the editor to say before it is asked to.
     */
    public fun placeCount(context: CommandContext, input: Input): Int =
        if (context.validateBlock(input.actorType, input.eventIndex, input.blockIndex) != null) 0 else (context.puttingBack(input.copy(everywhere = true)) as? PuttingBack.Ready)?.placeCount ?: 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = when (val outcome = context.puttingBack(input)) {
        is PuttingBack.Refused -> Applied.failed(outcome.rejection)
        is PuttingBack.Ready -> context.keepingTypes { context.requireBlockTypes.putAll(outcome.changed) }
    }

    /**
     * @param everywhere Whether every other call of the custom Block is replaced too, and the custom Block deleted unless something
     *   still uses it.
     */
    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int,
        @SerialName("blockIndex") val blockIndex: Int,
        @SerialName("everywhere") val everywhere: Boolean = false,
    )
}

private sealed interface PuttingBack {
    class Ready(val changed: List<BlockTypeDefinition>, val placeCount: Int) : PuttingBack

    class Refused(val rejection: Rejection) : PuttingBack
}

private fun CommandContext.puttingBack(input: PutBlocksBack.Input): PuttingBack {
    val type = requireType(input.actorType)
    val call = type.events[input.eventIndex].blocks[input.blockIndex] as? BlockDefinition.CallBlock
    if (call == null || call.block.isEmpty()) return PuttingBack.Refused(Rejection(CommandProblem.BLOCK_NOT_A_CALL))
    call.manager?.takeIf { it != type.name }?.let { return PuttingBack.Refused(Rejection(CommandProblem.BLOCKS_BACK_FROM_ANOTHER_TYPE, call.block, it)) }
    if (scopeOf(type).customBlockOf(call.block, null)?.word != null) return PuttingBack.Refused(Rejection(CommandProblem.BLOCK_NOT_A_CALL))
    validateCustomBlock(type.name, call.block)?.let { return PuttingBack.Refused(it) }
    val target = customBlockTarget(type.name, call.block)
    target.declarers.firstOrNull { it != target.owner }?.let { return PuttingBack.Refused(Rejection(CommandProblem.BLOCKS_BACK_FROM_REPLACED, target.name, it)) }
    val customBlock = declarationOf(target)
    val callers = when {
        !input.everywhere -> listOf(type.name)
        target.callers.manager != null -> listOf(target.owner)
        else -> target.callerTypes
    }

    val changed = LinkedHashMap<String, BlockTypeDefinition>()
    var placeCount = 0
    callers.map(::requireType).forEach { caller ->
        val events = caller.events.mapIndexed { eventIndex, event ->
            val indexes = if (input.everywhere) {
                event.blocks.indices.filter { index -> (event.blocks[index] as? BlockDefinition.CallBlock)?.let { target.callers.isCalledBy(caller.name, it.call) } == true }
            } else {
                listOf(input.blockIndex).takeIf { eventIndex == input.eventIndex }.orEmpty()
            }
            placeCount += indexes.size
            when (val outcome = withBlocksPutBack(caller, event, indexes, customBlock)) {
                is EventOutcome.Refused -> return PuttingBack.Refused(outcome.rejection)
                is EventOutcome.Ready -> outcome.event
            }
        }
        if (events != caller.events) changed[caller.name] = caller.withEvents(events)
    }
    if (input.everywhere && !isStillUsed(target, changed)) {
        val owner = changed[target.owner] ?: requireType(target.owner)
        changed[target.owner] = owner.withEventRemoved(owner.events.indexOfFirst { it.type.isCustomBlock && it.name == target.name })
    }
    return PuttingBack.Ready(changed.values.toList(), placeCount)
}

private sealed interface EventOutcome {
    class Ready(val event: EventDefinition) : EventOutcome

    class Refused(val rejection: Rejection) : EventOutcome
}

/**
 * [event] of [caller] with the Blocks of [customBlock] at each of [indexes], where it calls it.
 */
private fun CommandContext.withBlocksPutBack(caller: BlockTypeDefinition, event: EventDefinition, indexes: List<Int>, customBlock: EventDefinition): EventOutcome {
    if (indexes.isEmpty()) return EventOutcome.Ready(event)
    val scope = scopeOf(caller)
    val family = model.family
    val taken = (if (caller is ActorTypeDefinition) family.familyOf(family.rootOf(caller.name)) else listOf(caller.name)).flatMap { member -> requireType(member).properties.map { it.name } }
    val name = customBlock.name.orEmpty()
    // From the last one, so that those before it stay where they are.
    var current = event
    indexes.sortedDescending().forEach { index ->
        val before = current
        val done = when (val inlining = before.withBlocksOfCall(index, customBlock, scope, taken)) {
            is CallInlining.Refused -> return EventOutcome.Refused(
                when (val problem = inlining.problem) {
                    CallInlining.Problem.OnlyInCustomBlock -> Rejection(CommandProblem.BLOCKS_BACK_NOT_THE_SAME, name)
                    CallInlining.Problem.Decides -> Rejection(CommandProblem.BLOCKS_BACK_DECIDE_STATE, name)
                    is CallInlining.Problem.Parameter -> Rejection(CommandProblem.BLOCKS_BACK_PARAMETER, name, problem.name)
                },
            )
            is CallInlining.Done -> inlining
        }
        (validateLocalValuesIn(caller, done.event, previous = before.locals) ?: validateBlocks(done.event, done.range, scope))?.let { return EventOutcome.Refused(it) }
        current = done.event
    }
    return EventOutcome.Ready(current)
}

/**
 * Whether a Block, a value, a condition, or Kotlin still calls [target] with [changed] in place.
 */
private fun CommandContext.isStillUsed(target: CustomBlockTarget, changed: Map<String, BlockTypeDefinition>): Boolean {
    val project = model.withChanged(changed.values)
    return project.typesWithStandIns.any { type -> (target.callers.manager != null || type.name in target.callerTypes || type.name == target.owner) && type.events.any { event -> event.blocks.any { target.callers.isCalledBy(type.name, it) } } } ||
        kotlinUsagesOf(RelationSubject.CustomBlock(target.owner, target.name), project.typesWithStandIns, project.family).any()
}
