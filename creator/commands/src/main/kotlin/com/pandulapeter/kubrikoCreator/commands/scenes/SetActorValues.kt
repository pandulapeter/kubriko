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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.HexColorSerializer
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.mergePartOf
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

public object SetActorValues : WriteCommand<SetActorValues.Input> {
    override val name: String = "set_actor_values"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Scene(input.scene, listOf(input.actorId))

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorChanges(input.scene, listOf(input.changes))

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val previous = context.changeActorValues(input.scene, listOf(input.changes)).single()
        return Applied(
            inverse = Invocation(SetActorState, SetActorState.Input(input.scene, input.actorId, previous.state)),
            mergePart = mergePartOf(input.properties, SceneDocument.stateObject(previous.state).orEmpty(), propertiesOf(context, input)),
        )
    }

    private fun propertiesOf(context: CommandContext, input: Input): List<PropertyDefinition> {
        if (input.properties.isEmpty()) return emptyList()
        val actorType = context.readScene(input.scene).first { it.id == input.actorId }.typeId
        return ActorTypeFamily(context.requireBlockTypes.actorTypes.value).propertiesOf(actorType)
    }

    override fun mergeKey(input: Input): Any? = listOf(
        input.scene, input.actorId, input.x != null, input.y != null, input.width != null, input.height != null, input.rotation != null,
        input.scaleHorizontal != null, input.scaleVertical != null, input.color != null, input.name != null, input.properties.map { it.name },
    )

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
    ) {
        internal val changes get() = ActorValueChanges(actorId, x, y, width, height, rotation, scaleHorizontal, scaleVertical, color, name, properties)
    }
}
