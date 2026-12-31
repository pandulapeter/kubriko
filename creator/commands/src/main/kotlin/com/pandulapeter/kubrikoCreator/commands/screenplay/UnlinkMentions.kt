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
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NotATool
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.screenplay.PageLinks
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

/**
 * Turns the links of pages to files of the project ([Input.mentions]) into plain text, as each page is when it applies, so that nothing written to them meanwhile is lost: what a delete leaves of the mentions of what it
 * deleted. Its details name what it unlinked ([UNLINKED]); undo writes them back byte for byte ([RestoreMarkdown]).
 */
@OptIn(EditorMutation::class)
internal object UnlinkMentions : WriteCommand<UnlinkMentions.Input> {
    override val name = "unlink_mentions"
    override val description = ""
    override val inputSerializer: KSerializer<Input> = NotATool("UnlinkMentions")

    /**
     * The details' key of the pages changed, each with the files it no longer links to.
     */
    const val UNLINKED = "unlinked"

    override fun target(context: CommandContext, input: Input) = input.mentions.keys.firstOrNull()?.let(::markdownTargetOf)

    override fun targets(context: CommandContext, input: Input) = input.mentions.keys.mapTo(LinkedHashSet(), ::markdownTargetOf)

    override fun validate(context: CommandContext, input: Input): Rejection? = null

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied = withContext(context.ioDispatcher) {
        val previous = LinkedHashMap<String, String>()
        val unlinkedFrom = LinkedHashMap<String, List<String>>()
        try {
            input.mentions.forEach { (file, paths) ->
                val text = context.readMarkdown(file) ?: return@forEach
                var unlinked = text
                val unlinkedPaths = paths.filter { path -> PageLinks.withLinksToPathAsText(unlinked, file, path).let { without -> (without != unlinked).also { unlinked = without } } }
                if (unlinkedPaths.isNotEmpty()) {
                    context.writeMarkdown(file, unlinked)
                    previous[file] = text
                    unlinkedFrom[file] = unlinkedPaths
                }
            }
        } catch (exception: Exception) {
            previous.forEach { (written, before) -> runCatching { context.writeMarkdown(written, before, isExact = true) }.exceptionOrNull()?.let(exception::addSuppressed) }
            throw exception
        }
        Applied(
            inverse = if (previous.isEmpty()) null else Invocation(RestoreMarkdown, RestoreMarkdown.Input(previous)),
            isUnchanged = previous.isEmpty(),
            details = buildJsonObject { put(UNLINKED, JsonObject(unlinkedFrom.mapValues { (_, paths) -> JsonArray(paths.map(::JsonPrimitive)) })) },
        )
    }

    /**
     * @param mentions The pages to look in, each with the files the links to turn into text point at, by their paths from the
     *   project's root.
     */
    data class Input(
        val mentions: Map<String, List<String>>,
    )
}
