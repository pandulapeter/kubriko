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
import com.pandulapeter.kubrikoCreator.commands.validateIndex
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

public object MoveActorOrder : WriteCommand<MoveActorOrder.Input> {
    override val name: String = "move_actor_order"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Scene(input.scene, listOf(input.actorId))

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateSceneActor(input.scene, input.actorId)
        ?: input.index?.let { validateIndex(it, context.readScene(input.scene).lastIndex) }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingLayoutOf(input.scene) { change(context, input) }

    private suspend fun change(context: CommandContext, input: Input): Applied {
        val actors = context.readScene(input.scene).toMutableList()
        val index = actors.indexOfFirst { it.id == input.actorId }
        val actor = actors.removeAt(index)
        actors.add(input.index ?: actors.size, actor)
        context.writeScene(input.scene, actors)
        return Applied(inverse = Invocation(MoveActorOrder, input.copy(index = index)))
    }

    /**
     * @param index Where it goes among the Scene's Actors, or null for the end, however many there are by then.
     */
    @Serializable
    public data class Input(
        @SerialName("scene") val scene: String,
        @SerialName("actorId") val actorId: String,
        @SerialName("index") val index: Int? = null,
    )
}
