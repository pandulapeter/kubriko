/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import com.agentclientprotocol.model.PermissionOption
import com.agentclientprotocol.model.SessionUpdate
import com.agentclientprotocol.model.ToolCallContent

/**
 * An agent asking whether it may run [toolCall], waiting for the user to choose one of [options].
 *
 * @param id What tells this request from the conversation's others, so that an answer reaches only the one it was given to.
 */
public data class PermissionRequest(
    val toolCall: SessionUpdate.ToolCallUpdate,
    val options: List<PermissionOption>,
    val id: Long = 0,
) {
    /**
     * Whether the call edits, deletes, or moves files or runs a command through the agent's own tools. Only what a turn's
     * Undo may not put back ([UndoableEdits]) is asked about.
     */
    val isOutsideCreator: Boolean get() = toolCall.kind in PermissionHandler.changingKinds && CreatorToolName.of(toolCall.title) == null

    /**
     * The changes to files the call would make, as the agent shows them.
     */
    val diffs: List<ToolCallContent.Diff> get() = toolCall.content.orEmpty().filterIsInstance<ToolCallContent.Diff>()

    /**
     * What the call hands to its tool, as lines a user can read, without what the call's title and [diffs] show already. A
     * tool of another MCP server is often described by nothing else.
     */
    val input: String
        get() = toolCall.readableInput(
            shownElsewhere = (listOfNotNull(toolCall.title?.trim(), toolCall.title?.trim()?.trim('`')) + diffs.flatMap { listOfNotNull(it.oldText, it.newText) }).filterTo(HashSet()) { it.isNotBlank() },
        )

    /**
     * The files the call names that neither its title, its [input], nor its [diffs] shows.
     */
    val otherPaths: List<String>
        get() {
            val shown = toolCall.title.orEmpty() + "\n" + input
            return toolCall.locations.orEmpty().map { it.path }.distinct().filter { path -> diffs.none { it.path == path } && !shown.names(path) }
        }
}

/**
 * Whether [this] text holds [path] as a whole, not as a part of a longer one.
 */
private fun String.names(path: String) = Regex("(?<![\\w./\\\\-])" + Regex.escape(path) + "(?![\\w./\\\\-])").containsMatchIn(this)
