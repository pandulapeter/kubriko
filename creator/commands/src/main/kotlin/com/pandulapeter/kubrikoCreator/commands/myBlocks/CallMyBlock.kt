/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.myBlocks

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.withBlockInserted
import com.pandulapeter.kubrikoCreator.actors.withEventInserted
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.scopeOf
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateBlocks
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateWatchingKept
import com.pandulapeter.kubrikoCreator.commands.conversations.validateFitting
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One of the user's own Blocks called from an Event, or from a new routine that can wait for it, copied into the project first unless it has a copy, as one step.
 */
@OptIn(EditorMutation::class)
public object CallMyBlock : WriteCommand<CallMyBlock.Input> {
    override val name: String = "call_my_block"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget =
        CommandTarget.BlockType(input.actorType, input.eventIndex ?: context.blockTypes?.get(input.actorType)?.events?.lastIndex, blockIndex = input.index ?: input.eventIndex?.let { context.blockTypes?.get(input.actorType)?.events?.getOrNull(it) }?.blocks?.lastIndex)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = setOf(target(context, input), CommandTarget.BlockType(ProjectCustomBlocks.TYPE_NAME))

    override fun validate(context: CommandContext, input: Input): Rejection? = validatePlace(context, input) ?: when (val copying = context.copyingMyBlock(input.name)) {
        is MyBlockCopying.Refused -> copying.rejection
        is MyBlockCopying.Ready -> {
            val changed = context.changedBy(input, copying)
            val project = changed.fold(context.model) { project, type -> project.withType(type) }
            val type = changed.last()
            val scope = context.scopeOf(type, project)
            validateBlocks(type.events[input.eventIndex ?: type.events.lastIndex], listOf(blockIndexOf(context, input)), scope) ?: validateWatchingKept(context.requireType(input.actorType), type, scope)
        }
    }

    private fun validatePlace(context: CommandContext, input: Input): Rejection? =
        if (input.eventIndex != null) context.validateEvent(input.actorType, input.eventIndex) else context.validateType(input.actorType, allowsProject = true) ?: validateFitting(input.actorType, listOf(EventType.ROUTINE))

    /**
     * The types [copying] and the call after it change, the one with the call last.
     */
    private fun CommandContext.changedBy(input: Input, copying: MyBlockCopying.Ready): List<BlockTypeDefinition> {
        val isCallingShared = input.actorType == ProjectCustomBlocks.TYPE_NAME
        // New ones go after those there are, so the Event keeps its place.
        val type = if (isCallingShared) copying.shared else requireType(input.actorType)
        val call = BlockDefinition.CallBlock(copying.name)
        val caller = if (input.eventIndex == null) {
            type.withEventInserted(type.events.size, EventDefinition(EventType.ROUTINE, routine = RoutineNaming.freeName(scopeOf(type).routineNames), blocks = listOf(call)))
        } else {
            type.withBlockInserted(input.eventIndex, blockIndexOf(this, input), call)
        }
        return if (isCallingShared || copying.copied.isEmpty()) listOf(caller) else listOf(copying.shared, caller)
    }

    private fun blockIndexOf(context: CommandContext, input: Input) = (input.eventIndex?.let { context.requireType(input.actorType).events[it].blocks.size } ?: 0).let { input.index?.coerceIn(0, it) ?: it }

    override fun followed(input: Input, type: FollowedType): Input? = when {
        input.eventIndex == null -> input.copy(actorType = type.now.name)
        input.index == null -> type.event(input.eventIndex)?.let { input.copy(actorType = type.now.name, eventIndex = it) }
        else -> type.blockGap(input.eventIndex, input.index)?.let { input.copy(actorType = type.now.name, eventIndex = it.eventIndex, index = it.blockIndex) }
    }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        context.refreshMyBlocks()
        validate(context, input)?.let { return Applied.failed(it) }
        val changed = context.changedBy(input, context.copyingMyBlock(input.name) as MyBlockCopying.Ready)
        return context.keepingTypes { context.requireBlockTypes.putAll(changed) }
    }

    /**
     * @param eventIndex The Event the call goes into, or null for a new routine.
     * @param name What the Block is called in the library.
     * @param index Where the call goes, or null for last.
     */
    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int?,
        @SerialName("name") val name: String,
        @SerialName("index") val index: Int? = null,
    )
}
