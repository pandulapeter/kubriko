/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.conversations

import com.pandulapeter.kubrikoCreator.actors.ConversationNaming
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.renaming
import com.pandulapeter.kubrikoCreator.actors.withNames
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.FollowedPlaces
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.following
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.typesChangedBy
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Renames a conversation with every Block and condition that names it. Kotlin is left as it is, as for a routine's name.
 */
@OptIn(EditorMutation::class)
public object RenameConversation : WriteCommand<RenameConversation.Input> {
    override val name: String = "rename_conversation"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.BlockType(Conversations.TYPE_NAME)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateConversation(input.oldName)
        ?: validateRenamed(input.oldName, input.newName)
        ?: ConversationNaming.validate(input.newName, context.takenConversationNames().filter { it != input.oldName })?.let(::Rejection)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied =
        context.undoneByFollowing(following(input.oldName, input.newName) { from, to -> FollowedPlaces(types = typesNaming(from, to)) }) {
            context.keepingTypes { context.requireBlockTypes.putAll(context.typesNaming(input.oldName, input.newName)) }
        }

    /**
     * The types and conversations naming the conversation [from], itself among them, as they are once they call it [to].
     */
    private fun CommandContext.typesNaming(from: String, to: String) = typesChangedBy { it.withNames(renaming(NamedKind.CONVERSATION, from, to)) }

    @Serializable
    public data class Input(
        @SerialName("oldName") val oldName: String,
        @SerialName("newName") val newName: String,
    )
}
