/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.scenes

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

public object SetActorsValues : WriteCommand<SetActorsValues.Input> {
    override val name: String = "set_actors_values"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Scene(input.scene, input.actors.map { it.actorId })

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorChanges(input.scene, input.actors)

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingLayoutOf(input.scene) { change(context, input) }

    private suspend fun change(context: CommandContext, input: Input): Applied {
        val previous = context.changeActorValues(input.scene, input.actors)
        // What is typed goes to every Actor alike, so the first one's change stands for all.
        val first = input.actors.first()
        return Applied(
            inverse = Invocation(SetActorsState, SetActorsState.Input(input.scene, previous)),
            mergePart = context.mergePartOf(input.scene, first, previous.first { it.actorId == first.actorId }.state),
        )
    }

    override fun mergeKey(input: Input): Any? = if (input.isTyped) input.scene to input.actors.map { it.actorId to it.changedFields } else null

    /**
     * @param isTyped Whether the change is typed into the inspector of several Actors, which merges with what was typed into
     *   the same field before it; any other, such as a drag, is a step of its own.
     */
    @Serializable
    public data class Input(
        @SerialName("scene") val scene: String,
        @SerialName("actors") val actors: List<ActorValueChanges>,
        @Transient val isTyped: Boolean = false,
    )
}
