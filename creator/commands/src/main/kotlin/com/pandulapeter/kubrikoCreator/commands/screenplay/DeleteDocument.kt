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
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object DeleteDocument : WriteCommand<DeleteDocument.Input> {
    override val name: String = "delete_document"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.Document(input.document)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateDocument(input.document)

    override fun retainedBytes(input: Input): Long = 0

    /**
     * Undo writes the document's bytes back ([RestoreDocument]), so one that isn't UTF-8 text can be deleted too.
     */
    override suspend fun apply(context: CommandContext, input: Input): Applied = withContext(context.ioDispatcher) {
        val bytes = context.documents.readBytes(input.document) ?: return@withContext Applied.failed(context.missingDocument(input.document))
        context.documents.delete(input.document)
        Applied(inverse = Invocation(RestoreDocument, RestoreDocument.Input(input.document, bytes)))
    }

    @Serializable
    public data class Input(
        @SerialName("document") val document: String,
    )
}
