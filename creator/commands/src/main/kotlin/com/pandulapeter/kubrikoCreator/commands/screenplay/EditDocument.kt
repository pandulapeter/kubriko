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
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.screenplay.PageText
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@OptIn(EditorMutation::class)
public object EditDocument : WriteCommand<EditDocument.Input> {
    override val name: String = "edit_document"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.Document(input.document)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateDocument(input.document)

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input.text)

    /**
     * Refuses a text past [DOCUMENT_MAXIMUM_LENGTH] only when it is longer than the document was, so the user's own
     * longer document can still be edited.
     */
    override suspend fun apply(context: CommandContext, input: Input): Applied = change(context, input, isRestoring = false)

    /**
     * Brings back what the document held, however long it was.
     */
    override suspend fun restore(context: CommandContext, input: Input): Applied = change(context, input, isRestoring = true)

    private suspend fun change(context: CommandContext, input: Input, isRestoring: Boolean): Applied = withContext(context.ioDispatcher) {
        val previous = context.documents.read(input.document) ?: return@withContext Applied.failed(Rejection(CommandProblem.DOCUMENT_UNREADABLE, input.document))
        val text = input.section?.let { section ->
            PageText.withSectionReplaced(previous, section, input.text)
                ?: return@withContext Applied.failed(missingSection(input.document, section, previous))
        } ?: input.text
        if (!isRestoring && text.length > previous.length) validateDocumentText(text)?.let { return@withContext Applied.failed(it) }
        context.documents.write(input.document, text, isExact = input.isExact)
        Applied(inverse = Invocation(EditDocument, Input(input.document, previous, isExact = true)))
    }

    /**
     * Typing into one document, or one of its sections, is one step to undo.
     */
    override fun mergeKey(input: Input): Any? = Triple(input.document, input.section, name)

    /**
     * @param section The heading of the section [text] replaces, or null for the whole document.
     * @param isExact Whether [text] is what the document held, to be put back with its line breaks.
     */
    @Serializable
    public data class Input(
        @SerialName("document") val document: String,
        @SerialName("text") val text: String,
        @SerialName("section") val section: String? = null,
        @Transient internal val isExact: Boolean = false,
    )
}
