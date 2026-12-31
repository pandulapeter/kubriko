/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.screenplay

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.code.validateProjectFolderOnDisk
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.screenplay.DocumentNaming
import com.pandulapeter.kubrikoCreator.screenplay.PathMove
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object MoveDocument : WriteCommand<MoveDocument.Input> {
    override val name: String = "move_document"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget =
        CommandTarget.Document(if (context.documents.isKnown(input.newDocument)) input.newDocument else input.document)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = setOf(CommandTarget.Document(input.document), CommandTarget.Document(input.newDocument))

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateDocument(input.document)
        ?: if (input.newDocument == input.document) Rejection(CommandProblem.DOCUMENT_TAKEN, input.newDocument) else context.validateNewDocumentPath(input.newDocument, moved = input.document)

    /**
     * Moves a document back to its path, which the user may have chosen in a way Kubriko Creator wouldn't.
     */
    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateDocument(input.document)
        ?: DocumentNaming.kindProblemOf(input.newDocument)?.let(::Rejection)
        ?: context.validateFreeDocumentPath(input.newDocument, moved = input.document)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied =
        context.undoneByFollowing(followingMarkdown(input.document, input.newDocument)) { change(context, input, isFollowed = true) }

    override suspend fun restore(context: CommandContext, input: Input): Applied = change(context, input, isFollowed = false)

    private suspend fun change(context: CommandContext, input: Input, isFollowed: Boolean): Applied = withContext(context.ioDispatcher) {
        if (!input.newDocument.equals(input.document, ignoreCase = true) && context.documents.fileOf(input.newDocument).exists()) {
            return@withContext Applied.failed(Rejection(CommandProblem.DOCUMENT_TAKEN, input.newDocument))
        }
        if (isFollowed) context.validateProjectFolderOnDisk(input.newDocument)?.let { return@withContext Applied.failed(it) }
        if (!context.documents.move(input.document, input.newDocument)) return@withContext Applied.failed(Rejection(CommandProblem.DOCUMENT_NOT_MOVED, input.document))
        val applied = Applied(inverse = Invocation(MoveDocument, Input(input.newDocument, input.document)))
        if (isFollowed) context.withMentionsFollowed(listOf(PathMove(input.document, input.newDocument)), applied) else applied
    }

    @Serializable
    public data class Input(
        @SerialName("document") val document: String,
        @SerialName("newDocument") val newDocument: String,
    )
}
