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
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.removingFoldersMade
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import com.pandulapeter.kubrikoCreator.screenplay.PathMove
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object AddDocumentToScreenplay : WriteCommand<AddDocumentToScreenplay.Input> {
    override val name: String = "add_document_to_screenplay"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget =
        if (context.documents.isKnown(input.document)) CommandTarget.Document(input.document) else CommandTarget.Page(input.page)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = setOf(CommandTarget.Document(input.document), CommandTarget.Page(input.page))

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateDocument(input.document) ?: context.validateNewPageName(input.page)

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateDocument(input.document)
        ?: context.screenplay.existingName(input.page)?.let { Rejection(CommandProblem.PAGE_TAKEN, input.page) }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied =
        context.undoneByFollowing(followingMarkdown(input.document, PageNaming.pathOf(input.page))) {
            context.removingFoldersMade(FolderGroup.PAGES, PageNaming.folderOf(input.page)) { change(context, input, isRestoring = false) }
        }

    /**
     * Moves a page back that the user may have made longer than Kubriko Creator would, or not of UTF-8 text.
     */
    override suspend fun restore(context: CommandContext, input: Input): Applied =
        context.removingFoldersMade(FolderGroup.PAGES, PageNaming.folderOf(input.page), isRestoring = true) { change(context, input, isRestoring = true) }

    private suspend fun change(context: CommandContext, input: Input, isRestoring: Boolean): Applied = withContext(context.ioDispatcher) {
        if (context.screenplay.scanExistingName(input.page) != null) return@withContext Applied.failed(Rejection(CommandProblem.PAGE_TAKEN, input.page))
        if (!isRestoring) {
            val text = context.documents.read(input.document) ?: return@withContext Applied.failed(Rejection(CommandProblem.DOCUMENT_UNREADABLE, input.document))
            validatePageText(text)?.let { return@withContext Applied.failed(it) }
        }
        if (!context.documents.move(input.document, PageNaming.pathOf(input.page))) return@withContext Applied.failed(Rejection(CommandProblem.DOCUMENT_NOT_MOVED, input.document))
        context.screenplay.refresh()
        val applied = Applied(inverse = Invocation(MovePageToDocument, MovePageToDocument.Input(page = input.page, document = input.document)))
        if (isRestoring) applied else context.withMentionsFollowed(listOf(PathMove(input.document, PageNaming.pathOf(input.page))), applied)
    }

    @Serializable
    public data class Input(
        @SerialName("document") val document: String,
        @SerialName("page") val page: String,
    )
}
