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

public object RestoreActors : WriteCommand<RestoreActors.Input> {
    override val name: String = "restore_actors"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Scene(input.scene)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateRestorations(input.scene, input.actors)

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateRestorations(input.scene, input.actors, isRestoring = true)

    override fun retainedBytes(input: Input): Long = input.actors.sumOf { retainedBytesOf(it.state) }

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingLayoutOf(input.scene) { change(context, input) }

    private suspend fun change(context: CommandContext, input: Input): Applied {
        val restored = context.restoreActors(input.scene, input.actors)
        val restoredIds = restored.actors.map { it.id }
        return Applied(
            inverse = Invocation(RemoveActors, RemoveActors.Input(input.scene, restoredIds)),
            result = buildJsonObject { putJsonArray("actorIds") { restoredIds.forEach { add(it) } } },
            broughtBack = restored,
        )
    }

    @Serializable
    public data class Input(
        @SerialName("scene") val scene: String,
        @SerialName("actors") val actors: List<Restored>,
    )

    /**
     * @param actorIndex Where it goes among the Scene's Actors, or null for the end, however many there are by then.
     */
    @Serializable
    public data class Restored(
        @SerialName("actorIndex") val actorIndex: Int? = null,
        @SerialName("typeId") val typeId: String,
        @SerialName("state") val state: String,
        @SerialName("actorId") val actorId: String? = null,
    )
}
