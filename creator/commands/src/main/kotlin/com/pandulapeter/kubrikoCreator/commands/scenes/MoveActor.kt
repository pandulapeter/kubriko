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
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

public object MoveActor : WriteCommand<MoveActor.Input> {
    override val name: String = "move_actor"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Scene(input.scene, listOf(input.actorId))

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateSceneActor(input.scene, input.actorId) ?: when {
        !input.x.isFinite() || !input.y.isFinite() -> Rejection(CommandProblem.NUMBER_INVALID)
        SceneDocument.positionOf(context.readScene(input.scene).requireActor(input.actorId).state) == null -> Rejection(CommandProblem.SCENE_ACTOR_WITHOUT_POSITION, input.actorId)
        else -> null
    }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingLayoutOf(input.scene) { change(context, input) }

    private suspend fun change(context: CommandContext, input: Input): Applied {
        val state = context.readScene(input.scene).requireActor(input.actorId).state
        val moved = SetActorsState.ActorState(input.actorId, checkNotNull(SceneDocument.withPosition(state, input.x, input.y)))
        val previous = context.replaceStates(input.scene, listOf(moved)).single()
        // The state as it was, since its position alone would leave the rest laid out as Kubriko Creator does.
        return Applied(inverse = Invocation(SetActorState, SetActorState.Input(input.scene, input.actorId, previous.state)))
    }

    @Serializable
    public data class Input(
        @SerialName("scene") val scene: String,
        @SerialName("actorId") val actorId: String,
        @SerialName("x") val x: Float,
        @SerialName("y") val y: Float,
    )
}
