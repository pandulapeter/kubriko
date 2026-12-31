/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

/**
 * One step of the undo or redo history: the change that [revert] reverts and [reapply] makes again.
 *
 * @param conversationId The tool address of the assistant's conversation that made the change, if one did.
 * @param revision The project's revision once the change was made ([ChangeLog]), kept while it is stepped, since it tells
 *   which turn of the conversation made it.
 * @param isByAi Whether an AI client made the change.
 * @param contentHashes A hash of each type and Scene [revert] and [reapply] touch, as it was right after the change was made
 *   or stepped ([CommandContext.contentHashesOf]), so that a step whose type or Scene changed outside Kubriko Creator since
 *   is dropped instead of applied.
 * @param contentHashesBefore The same for those types right before it, which the step before this one left unless they changed
 *   outside in between.
 * @param mergePart The change's [Applied.mergePart].
 * @param commandName The change the user made, which names the step in both directions, kept while it is stepped, since what
 *   [reapply] is then may only put back what the change made.
 */
public data class HistoryEntry(
    val revert: Invocation<*>,
    val reapply: Invocation<*>,
    val conversationId: String? = null,
    val revision: Int = 0,
    val isByAi: Boolean = false,
    val contentHashes: Map<CommandTarget, Int> = emptyMap(),
    internal val contentHashesBefore: Map<CommandTarget, Int> = emptyMap(),
    val mergePart: Any? = null,
    internal val commandName: String = reapply.commandName,
) {
    /**
     * About how many bytes the step keeps in memory ([WriteCommand.retainedBytes]), both ways.
     */
    internal val retainedBytes: Long by lazy { revert.retainedBytes + reapply.retainedBytes }
}
