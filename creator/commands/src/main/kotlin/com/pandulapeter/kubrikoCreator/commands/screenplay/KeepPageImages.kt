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
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NotATool
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceFiles
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.screenplay.PageImages
import com.pandulapeter.kubrikoCreator.screenplay.PageLinks
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import com.pandulapeter.kubrikoCreator.screenplay.PathMove
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import java.io.File

/**
 * Gives each page of [Input.pages] a copy of each image it shows of those given ([Input.images]) next to it, as a page's
 * own images are kept, and shows the copies instead: what deleted sprites leave of the pages' pictures of them, so they
 * still show what they did. A page that no longer shows one is left alone. Undo writes the pages back byte for byte
 * and deletes the copies.
 */
@OptIn(EditorMutation::class)
internal object KeepPageImages : WriteCommand<KeepPageImages.Input> {
    override val name = "keep_page_images"
    override val description = ""
    override val inputSerializer: KSerializer<Input> = NotATool("KeepPageImages")

    override fun target(context: CommandContext, input: Input) = input.pages.keys.firstOrNull()?.let(::markdownTargetOf)

    override fun retainedBytes(input: Input): Long = input.images.values.sumOf { it.size.toLong() }

    override fun targets(context: CommandContext, input: Input) = input.pages.keys.mapTo(LinkedHashSet(), ::markdownTargetOf)

    override fun validate(context: CommandContext, input: Input): Rejection? = null

    override suspend fun apply(context: CommandContext, input: Input): Applied = withContext(context.ioDispatcher) {
        val previous = LinkedHashMap<String, String>()
        val copies = ArrayList<File>()
        try {
            input.pages.forEach { (pagePath, paths) ->
                val page = PageNaming.nameOf(pagePath) ?: return@forEach
                val text = context.readMarkdown(pagePath) ?: return@forEach
                val shown = PageLinks.linksOf(text).filter { it.isImage }.mapTo(HashSet()) { PageLinks.resolve(pagePath, it.destination) }
                val kept = paths.filter { it in shown }.ifEmpty { return@forEach }
                val folder = File(context.project.rootDirectory, pagePath).parentFile
                val taken = folder.list().orEmpty().mapTo(HashSet()) { it.lowercase() }
                val moves = kept.map { path ->
                    val copyPath = PageImages.nextPathOf(page, path.substringAfterLast('.').lowercase()) { File(it).name.lowercase() in taken }
                    copies += ReplaceFiles.writeNew(context, copyPath, input.images.getValue(path))
                    taken += File(copyPath).name.lowercase()
                    PathMove(path, copyPath)
                }
                context.writeMarkdown(pagePath, PageLinks.withMovesFollowed(text, pagePath, moves))
                previous[pagePath] = text
            }
        } catch (exception: Exception) {
            previous.forEach { (written, before) -> runCatching { context.writeMarkdown(written, before, isExact = true) }.exceptionOrNull()?.let(exception::addSuppressed) }
            copies.forEach { copy -> runCatching { ReplaceFiles.delete(context, copy) }.exceptionOrNull()?.let(exception::addSuppressed) }
            throw exception
        }
        val restoring = listOfNotNull(
            previous.takeIf { it.isNotEmpty() }?.let { Invocation(RestoreMarkdown, RestoreMarkdown.Input(it)) },
            copies.takeIf { it.isNotEmpty() }?.let { files -> Invocation(ReplaceFiles, ReplaceFiles.Input(files.associate { context.projectPathOf(it) to null })) },
        )
        if (restoring.isEmpty()) Applied(inverse = null, isUnchanged = true) else Applied(inverse = Invocation(CompositeCommand, CompositeCommand.Input(restoring)))
    }

    /**
     * @param images What each image's file holds, read before it is deleted, by its path from the project's root.
     * @param pages The pages to look in, each with the images it shows, by their paths from the project's root.
     */
    class Input(
        val images: Map<String, ByteArray>,
        val pages: Map<String, List<String>>,
    )
}
