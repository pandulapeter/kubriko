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

import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.withEventMoved
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.validateIndex
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object MoveEvent : WriteCommand<MoveEvent.Input> {
    override val name: String = "move_event"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, eventIndex = input.targetIndex)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateEvent(input.actorType, input.eventIndex)
        // The shared custom Blocks' order isn't saved: their files load sorted by name.
        ?: Rejection(CommandProblem.PROJECT_BLOCK_NOT_MOVED).takeIf { input.actorType == ProjectCustomBlocks.TYPE_NAME }
        ?: validateIndex(input.targetIndex, context.requireType(input.actorType).events.lastIndex)

    override fun followed(input: Input, type: FollowedType): Input? {
        val eventIndex = type.event(input.eventIndex) ?: return null
        return type.eventMoveTarget(input.eventIndex, input.targetIndex)?.let { input.copy(actorType = type.now.name, eventIndex = eventIndex, targetIndex = it) }
    }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingTypes {
        context.requireBlockTypes.put(context.requireType(input.actorType).withEventMoved(input.eventIndex, input.targetIndex))
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int,
        @SerialName("targetIndex") val targetIndex: Int,
    )
}
