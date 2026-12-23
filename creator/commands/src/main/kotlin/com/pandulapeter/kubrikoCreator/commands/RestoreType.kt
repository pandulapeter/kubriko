/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.isTypeNameTakenElsewhere
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateRestoredTypeName
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.DeleteManagerType
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer

/**
 * Brings a deleted type back as it was, even one [CreateActorType] or [CreateManagerType] wouldn't make: what undoes a
 * delete. Kubriko Creator's own building block; not a tool.
 */
@OptIn(EditorMutation::class)
internal object RestoreType : WriteCommand<RestoreType.Input> {
    override val name = "restore_type"
    override val description = ""
    override val inputSerializer: KSerializer<Input> = NotATool("RestoreType")

    override fun commandName(input: Input) = if (input.definition is ActorTypeDefinition) CreateActorType.name else CreateManagerType.name

    override fun target(context: CommandContext, input: Input) = CommandTarget.BlockType(input.definition.name)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateRestoredTypeName(input.definition.name, input.wasNameTakenElsewhere)

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val name = input.definition.name
        context.requireBlockTypes.put(input.definition)
        val deleting = if (input.definition is ActorTypeDefinition) {
            Invocation(DeleteActorType, DeleteActorType.Input(name, keepsUsages = true))
        } else {
            Invocation(DeleteManagerType, DeleteManagerType.Input(name, keepsUsages = true))
        }
        return Applied(inverse = deleting)
    }

    /**
     * What brings back [definition], about to be deleted.
     */
    fun of(context: CommandContext, definition: BlockTypeDefinition): Invocation<*> = Invocation(RestoreType, Input(definition, context.isTypeNameTakenElsewhere(definition.name)))

    /**
     * @param wasNameTakenElsewhere Whether something besides the types had the type's name already when it was deleted
     *   ([isTypeNameTakenElsewhere]), which then doesn't stop it from coming back.
     */
    data class Input(
        val definition: BlockTypeDefinition,
        val wasNameTakenElsewhere: Boolean,
    )
}
