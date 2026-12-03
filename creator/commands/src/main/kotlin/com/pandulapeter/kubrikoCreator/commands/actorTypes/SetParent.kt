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
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Gives an Actor type another parent, with the Properties a hand-written class needs it to have.
 */
@OptIn(EditorMutation::class)
public object SetParent : WriteCommand<SetParent.Input> {
    override val name: String = "set_parent"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorType(input.actorType) ?: input.parent?.let { parent ->
        val family = ActorTypeFamily(context.requireBlockTypes.actorTypes.value).familyOf(input.actorType)
        context.validateNewParent(input.actorType, parent, family.flatMap { context.requireActorType(it).properties })
            ?: context.requireBlockTypes.actorTypes.value.map { if (it.name == input.actorType) it.copy(parent = parent) else it }.let { actorTypes ->
                validateFamilyCustomBlocks(actorTypes, parent) ?: validateNoRecursion(actorTypes + context.requireBlockTypes.managerTypes.value)
            }
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireActorType(input.actorType)
        val missing = context.requireBlockTypes.kotlinParents.value.firstOrNull { it.qualifiedName == input.parent }?.propertiesMissingFrom(definition).orEmpty()
        context.requireBlockTypes.put(definition.copy(parent = input.parent, properties = definition.properties + missing))
        val inverse = Invocation(SetParent, input.copy(parent = definition.parent))
        return Applied(
            inverse = if (missing.isEmpty()) {
                inverse
            } else {
                Invocation(CompositeCommand, CompositeCommand.Input(listOf(inverse) + missing.map { Invocation(RemoveProperty, RemoveProperty.Input(input.actorType, it.name, keepsUsages = true)) }))
            },
        )
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("parent") val parent: String? = null,
    )
}
