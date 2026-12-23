/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.folders

import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.FollowedPlaces
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateType
import com.pandulapeter.kubrikoCreator.commands.following
import com.pandulapeter.kubrikoCreator.commands.screenplay.markdownFollowing
import com.pandulapeter.kubrikoCreator.commands.screenplay.typeMoves
import com.pandulapeter.kubrikoCreator.commands.screenplay.withMentionsFollowed
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object MoveToFolder : WriteCommand<MoveToFolder.Input> {
    override val name: String = "move_to_folder"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.type)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateType(input.type)
        ?: context.validateFolder(FolderGroup.of(context.requireType(input.type).kind), input.folder)

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(type = type.now.name)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val moves = context.typeMoves(input.type, newFolder = input.folder)
        val following = following(context.requireType(input.type).folder, input.folder) { from, _ -> placesMentioningTypeIn(from, input.type) }
        return context.undoneByFollowing(following) { context.withMentionsFollowed(moves, restore(context, input)) }
    }

    /**
     * The pages mentioning the type [type] in the folder [folder], as they are once they mention it where it is.
     */
    private fun CommandContext.placesMentioningTypeIn(folder: String, type: String): FollowedPlaces {
        val moves = typeMoves(type, newFolder = folder).map { it.reversed() }
        return FollowedPlaces(onDisk = { FollowedPlaces(markdown = markdownFollowing(moves)) })
    }

    override suspend fun restore(context: CommandContext, input: Input): Applied {
        val definition = context.requireType(input.type)
        context.requireBlockTypes.put(definition.withFolder(input.folder))
        return Applied(inverse = Invocation(MoveToFolder, input.copy(folder = definition.folder)))
    }

    @Serializable
    public data class Input(
        @SerialName("type") val type: String,
        @SerialName("folder") val folder: String,
    )
}
