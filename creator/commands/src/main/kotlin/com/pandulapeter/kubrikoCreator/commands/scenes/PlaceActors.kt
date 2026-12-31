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
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.putJsonArray

public object PlaceActors : WriteCommand<PlaceActors.Input> {
    override val name: String = "place_actors"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Scene(input.scene)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validatePlacements(input.scene, input.actors)

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingLayoutOf(input.scene) { change(context, input) }

    private suspend fun change(context: CommandContext, input: Input): Applied {
        val placed = when (val result = context.placeActors(input.scene, input.actors)) {
            is Placed.Done -> result.actors
            is Placed.Failed -> return Applied.failed(result.rejection)
        }
        return Applied(
            inverse = Invocation(RemoveActors, RemoveActors.Input(input.scene, placed.map { it.id })),
            result = buildJsonObject { putJsonArray("actorIds") { placed.forEach { add(it.id) } } },
            target = CommandTarget.Scene(input.scene, placed.map { it.id }),
        )
    }

    @Serializable
    public data class Input(
        @SerialName("scene") val scene: String,
        @SerialName("actors") val actors: List<Placement>,
    )

    @Serializable
    public data class Placement(
        @SerialName("actorType") val actorType: String,
        @SerialName("x") val x: Float,
        @SerialName("y") val y: Float,
        @SerialName("actorId") val actorId: String? = null,
    )
}
