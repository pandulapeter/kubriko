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

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.context.RelationKind
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.projectRelations
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object SetOnlyParent : WriteCommand<SetOnlyParent.Input> {
    override val name: String = "set_only_parent"
    override val description: String = "Sets whether an Actor type is only there for others to inherit from, so that no Actor of its own is placed or added."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorType(input.actorType)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        if (input.isOnlyParent) {
            val places = context.projectRelations().to(RelationSubject.Type(input.actorType))
                .filter { it.kind == RelationKind.PLACES || it.kind == RelationKind.ADDS }
                .map { it.place.owner.toString() }
                .distinct()
            if (places.isNotEmpty()) return Applied.failed(Rejection(CommandProblem.ONLY_PARENT_HAS_ACTORS, input.actorType, places.joinToString()))
        }
        val definition = context.requireActorType(input.actorType)
        context.requireBlockTypes.put(definition.copy(isOnlyParent = input.isOnlyParent))
        return Applied(inverse = Invocation(SetOnlyParent, input.copy(isOnlyParent = definition.isOnlyParent)))
    }

    @Serializable
    public data class Input(
        @Description(Descriptions.ACTOR_TYPE_NAME)
        @SerialName("actorType") val actorType: String,
        @Description("Whether it is only a parent.")
        @SerialName("isOnlyParent") val isOnlyParent: Boolean,
    )
}
