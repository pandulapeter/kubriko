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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.withPropertyInserted
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.customEvents.validatePropertyAgainstCustomEvents
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorsState
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object AddProperty : WriteCommand<AddProperty.Input> {
    override val name: String = "add_property"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateType(input.actorType)
        ?: context.requireType(input.actorType).let { type -> context.validateProperty(input.property, type.properties, type.kind) }
        ?: context.validateInheritedKind(input.actorType, input.property)
        ?: context.validatePropertyAgainstParameters(input.actorType, input.property.name)
        ?: context.validatePropertyAgainstCustomEvents(input.actorType, input.property.name)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireType(input.actorType)
        context.requireBlockTypes.put(definition.withPropertyInserted(input.index ?: definition.properties.size, input.property))
        val replaced = try {
            val family = ActorTypeFamily(context.requireBlockTypes.actorTypes.value).familyOf(input.actorType).toSet()
            context.changeSceneStates(family) { it.withoutMismatchedValue(input.property.name, PropertyKind.of(input.property)) }
        } catch (exception: Exception) {
            context.requireBlockTypes.put(definition)
            throw exception
        }
        val removal = Invocation(RemoveProperty, RemoveProperty.Input(input.actorType, input.property.name, keepsUsages = true))
        if (replaced.isEmpty()) return Applied(inverse = removal)
        val restoredStates = replaced.map { (scene, states) ->
            Invocation(SetActorsState, SetActorsState.Input(scene, states.map { (id, state) -> SetActorsState.ActorState(id, state) }), isRestoring = true)
        }
        return Applied(inverse = Invocation(CompositeCommand, CompositeCommand.Input(listOf(removal.copy(isRestoring = true)) + restoredStates)))
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("property") val property: PropertyDefinition,
        @SerialName("index") val index: Int? = null,
    )
}
