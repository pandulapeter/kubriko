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

import com.pandulapeter.kubrikoCreator.actors.HexColorSerializer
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

public object SetActorValues : WriteCommand<SetActorValues.Input> {
    override val name: String = "set_actor_values"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Scene(input.scene, listOf(input.actorId))

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorChanges(input.scene, listOf(input.changes))

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingLayoutOf(input.scene) { change(context, input) }

    private suspend fun change(context: CommandContext, input: Input): Applied {
        val previous = context.changeActorValues(input.scene, listOf(input.changes)).single()
        return Applied(
            inverse = Invocation(SetActorState, SetActorState.Input(input.scene, input.actorId, previous.state)),
            mergePart = context.mergePartOf(input.scene, input.changes, previous.state),
        )
    }

    override fun mergeKey(input: Input): Any? = if (input.isTyped) Triple(input.scene, input.actorId, input.changes.changedFields) else null

    /**
     * @param isTyped Whether the change is typed, which merges with what was typed into the same field before it, unlike a
     *   choice, each of which is a step; the inspector says which, and the AI's changes count as typed.
     */
    @Serializable
    public data class Input(
        @SerialName("scene") val scene: String,
        @SerialName("actorId") val actorId: String,
        @SerialName("x") val x: Float? = null,
        @SerialName("y") val y: Float? = null,
        @SerialName("width") val width: Float? = null,
        @SerialName("height") val height: Float? = null,
        @SerialName("rotation") val rotation: Float? = null,
        @SerialName("scaleHorizontal") val scaleHorizontal: Float? = null,
        @SerialName("scaleVertical") val scaleVertical: Float? = null,
        @SerialName("color") @Serializable(with = HexColorSerializer::class) val color: Long? = null,
        @SerialName("name") val name: String? = null,
        @SerialName("properties") val properties: List<ActorValueChanges.PropertyValue> = emptyList(),
        @Transient val isTyped: Boolean = true,
    ) {
        internal val changes get() = ActorValueChanges(actorId, x, y, width, height, rotation, scaleHorizontal, scaleVertical, color, name, properties)
    }
}
