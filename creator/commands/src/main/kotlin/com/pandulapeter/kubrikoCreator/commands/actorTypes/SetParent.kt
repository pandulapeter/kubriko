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
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object SetParent : WriteCommand<SetParent.Input> {
    override val name: String = "set_parent"
    override val description: String = "Makes an Actor type inherit from another one, like GameMaker's parent objects, or from none. It gets the parent's " +
        "Properties (a Property of its own with the same name only changes the initial value) and Events (an Event of its own of the same kind " +
        "replaces the parent's, and a runParentEvent Block runs the parent's there), and the parent stands for it in collision Events and " +
        "other Blocks that name an Actor type."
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
        context.requireBlockTypes.put(definition.copy(parent = input.parent))
        return Applied(inverse = Invocation(SetParent, input.copy(parent = definition.parent)))
    }

    @Serializable
    public data class Input(
        @Description(Descriptions.ACTOR_TYPE_NAME)
        @SerialName("actorType") val actorType: String,
        @Description("The name of the Actor type it inherits from, or none for no parent.")
        @SerialName("parent") val parent: String? = null,
    )
}
