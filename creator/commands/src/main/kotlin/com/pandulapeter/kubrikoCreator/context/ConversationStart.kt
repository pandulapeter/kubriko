/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.foundation.englishWith
import com.pandulapeter.kubrikoCreator.project.GameNotes
import kotlinx.coroutines.withContext

/**
 * What an assistant conversation is told about the project at its start: why it may not be changed, if so, the digest, then the screenplay's page index
 * ([PageIndexText]), the folders' own rules ([FolderRules]) the agent doesn't read by itself, and then the game's
 * notes, cut short past [NOTES_LIMIT] characters.
 */
public object ConversationStart {
    private const val NOTES_LIMIT = 6_000

    /**
     * @param readsClaudeFiles Whether the agent reads the `CLAUDE.md` of the folders it works in by itself.
     */
    public suspend fun of(context: CommandContext, readsClaudeFiles: Boolean = true): String {
        val notes = withContext(context.ioDispatcher) { GameNotes.read(context.project.rootDirectory) }?.trim()?.takeIf { it.isNotEmpty() }
        val pages = withContext(context.ioDispatcher) { context.screenplayTexts().pages }
        val rules = withContext(context.ioDispatcher) { FolderRules.listed(context.project.rootDirectory, readsClaudeFiles) }
        val readOnly = context.rejectChanges()?.let { "${it.reason.englishWith(it.arguments)} Change none of its files.\n\n" }.orEmpty()
        return readOnly + DigestText.of(context.projectDigest()) + PageIndexText.of(pages)?.let { "\n\n$it" }.orEmpty() + rules?.let { "\n\n$it" }.orEmpty() + notes?.let { "\n\nThe game's notes (${GameNotes.FILE_NAME}):\n" + it.take(NOTES_LIMIT) + if (it.length > NOTES_LIMIT) "\n…(the file has the rest)" else "" }.orEmpty()
    }
}
