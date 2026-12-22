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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeNaming
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.keepingScenes
import com.pandulapeter.kubrikoCreator.commands.screenplay.typeMoves
import com.pandulapeter.kubrikoCreator.commands.screenplay.withMentionsFollowed
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object RenameActorType : WriteCommand<RenameActorType.Input> {
    override val name: String = "rename_actor_type"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(if (context.blockTypes?.actorType(input.newName) != null) input.newName else input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorType(input.actorType)
        ?: validateRenamed(input.actorType, input.newName)
        ?: BlockTypeNaming.validate(input.newName, context.takenTypeNames() - input.actorType)?.let(::Rejection)

    override suspend fun apply(context: CommandContext, input: Input): Applied = keepingScenes { replaced ->
        val moves = context.typeMoves(input.actorType, newName = input.newName)
        context.renameTypeWithItsSceneEntries(input.actorType, input.newName, replaced)?.let { return@keepingScenes Applied.failed(it) }
        context.withMentionsFollowed(moves, Applied(inverse = Invocation(RenameActorType, Input(actorType = input.newName, newName = input.actorType))))
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("newName") val newName: String,
    )
}
