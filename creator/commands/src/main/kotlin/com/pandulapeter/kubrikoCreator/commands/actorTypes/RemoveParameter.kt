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
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.actors.isOwnValueCheckedOrNamedInKotlin
import com.pandulapeter.kubrikoCreator.actors.withArgumentsRemoved
import com.pandulapeter.kubrikoCreator.actors.withParameterRemoved
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object RemoveParameter : WriteCommand<RemoveParameter.Input> {
    override val name: String = "remove_parameter"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateParameter(input.actorType, input.customBlock, input.parameter) ?: run {
        val target = context.customBlockTarget(input.actorType, input.customBlock)
        target.declarers.firstOrNull { declarer ->
            context.requireType(declarer).customBlocks.any { it.name == input.customBlock && isOwnValueCheckedOrNamedInKotlin(it, input.parameter) }
        }?.let { Rejection(CommandProblem.PARAMETER_STILL_CHECKED, input.parameter, it) }
    }

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(actorType = type.now.name)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val target = context.customBlockTarget(input.actorType, input.customBlock)
        return context.changeCustomBlock(target) { type ->
            (if (type.name in target.declarers) type.withParameterRemoved(input.customBlock, input.parameter) else type)
                .let { if (it.name in target.callerTypes) it.withArgumentsRemoved(target.callers, input.parameter) else it }
        }
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("customBlock") val customBlock: String,
        @SerialName("parameter") val parameter: String,
    )
}
