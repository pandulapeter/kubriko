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

import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.DeletingCommand
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.deleteWithUsages
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object DeleteConversation : DeletingCommand<DeleteConversation.Input> {
    override val name: String = "delete_conversation"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun subject(input: Input): RelationSubject = RelationSubject.Conversation(input.conversation)

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.BlockType(Conversations.TYPE_NAME)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateConversation(input.conversation)

    override fun retainedBytes(input: Input): Long = 0

    // It goes as one of the places declaring it.
    override suspend fun apply(context: CommandContext, input: Input): Applied = context.deleteWithUsages(subject(input), delete = null)

    @Serializable
    public data class Input(
        @SerialName("conversation") val conversation: String,
    )
}
