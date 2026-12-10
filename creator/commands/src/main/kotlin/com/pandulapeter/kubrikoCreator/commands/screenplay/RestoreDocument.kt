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
import com.pandulapeter.kubrikoCreator.commands.NotATool
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.screenplay.DocumentNaming
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer

/**
 * Writes a document [DeleteDocument] deleted back byte for byte, whatever its name, length, and encoding, which the
 * user may have given it, and never over a file made since.
 */
@OptIn(EditorMutation::class)
internal object RestoreDocument : WriteCommand<RestoreDocument.Input> {
    override val name = "restore_document"
    override val description = ""
    override val inputSerializer: KSerializer<Input> = NotATool("RestoreDocument")

    override fun target(context: CommandContext, input: Input) = CommandTarget.Document(input.document)

    override fun retainedBytes(input: Input): Long = input.bytes.size.toLong()

    override fun validate(context: CommandContext, input: Input): Rejection? =
        DocumentNaming.kindProblemOf(input.document)?.let(::Rejection) ?: context.validateFreeDocumentPath(input.document)

    override suspend fun apply(context: CommandContext, input: Input): Applied = withContext(context.ioDispatcher) {
        if (!context.documents.restore(input.document, input.bytes)) return@withContext Applied.failed(Rejection(CommandProblem.DOCUMENT_TAKEN, input.document))
        Applied(inverse = Invocation(DeleteDocument, DeleteDocument.Input(input.document)))
    }

    class Input(
        val document: String,
        val bytes: ByteArray,
    )
}
