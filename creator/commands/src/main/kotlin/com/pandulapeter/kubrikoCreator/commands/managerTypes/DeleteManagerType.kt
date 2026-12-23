/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.managerTypes

import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.DeletingCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.RestoreType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireManagerType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.targetsDeletedWithType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateManagerType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.withKotlinBodiesDeleted
import com.pandulapeter.kubrikoCreator.commands.deleteWithUsages
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@OptIn(EditorMutation::class)
public object DeleteManagerType : DeletingCommand<DeleteManagerType.Input> {
    override val name: String = "delete_manager_type"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun subject(input: Input): RelationSubject = RelationSubject.Type(input.managerType)

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.managerType)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = context.targetsDeletedWithType(input.managerType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateManagerType(input.managerType)

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(managerType = type.now.name)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        if (!input.keepsUsages) return context.deleteWithUsages(subject(input), Invocation(DeleteManagerType, input.copy(keepsUsages = true)))
        val definition = context.requireManagerType(input.managerType)
        val restoring = RestoreType.of(context, definition)
        context.requireBlockTypes.delete(input.managerType)
        return context.withKotlinBodiesDeleted(definition, Applied(inverse = restoring))
    }

    /**
     * @param keepsUsages Whether it deletes only the Manager type itself, leaving what refers to it: the last part of the delete, after
     *   [deleteWithUsages] cleaned that up, and what undoes its creation, which leaves what referred to it before as it was.
     */
    @Serializable
    public data class Input(
        @SerialName("managerType") val managerType: String,
        @Transient val keepsUsages: Boolean = false,
    )
}
