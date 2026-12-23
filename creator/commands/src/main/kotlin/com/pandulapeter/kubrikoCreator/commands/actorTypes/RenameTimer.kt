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
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.timerNames
import com.pandulapeter.kubrikoCreator.actors.withTimerRenamed
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.following
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object RenameTimer : WriteCommand<RenameTimer.Input> {
    override val name: String = "rename_timer"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateType(input.actorType) ?: run {
        val timerNames = context.timerNamesOf(input.actorType)
        when {
            input.oldName !in timerNames ->
                SimilarNames.rejection(LookupProblem.TIMER_UNKNOWN, LookupProblem.TIMER_UNKNOWN_SIMILAR, input.oldName, timerNames, input.actorType, input.oldName)
            else -> validateRenamed(input.oldName, input.newName) ?: TimerNaming.validate(input.newName)?.let(::Rejection) ?: if (input.newName in timerNames) Rejection(CommandProblem.TIMER_TAKEN) else null
        }
    }

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(actorType = type.now.name)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val following = following(input.oldName, input.newName) { from, to -> placesInTimerSharers(input.actorType) { it.withTimerRenamed(from, to) } }
        return context.undoneByFollowing(following) {
            context.keepingTypes {
                context.timerSharersOf(input.actorType).map(context::requireType).filter { input.oldName in it.timerNames }.forEach { context.requireBlockTypes.put(it.withTimerRenamed(input.oldName, input.newName)) }
            }
        }
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("oldName") val oldName: String,
        @SerialName("newName") val newName: String,
    )
}
