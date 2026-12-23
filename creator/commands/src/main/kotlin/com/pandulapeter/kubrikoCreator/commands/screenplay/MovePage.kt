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
import com.pandulapeter.kubrikoCreator.commands.FollowedPlaces
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.removingFoldersMade
import com.pandulapeter.kubrikoCreator.commands.following
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.commands.validateRenamed
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import com.pandulapeter.kubrikoCreator.screenplay.PathMove
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.io.File

@OptIn(EditorMutation::class)
public object MovePage : WriteCommand<MovePage.Input> {
    override val name: String = "move_page"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.Page(if (context.screenplay.existingName(input.newPage) == input.newPage) input.newPage else input.page)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> =
        setOf(CommandTarget.Page(input.page), CommandTarget.Page(input.newPage)) + input.imageMoves.flatMap { listOf(CommandTarget.File(it.from), CommandTarget.File(it.to)) }

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validatePage(input.page)
        ?: validateRenamed(input.page, input.newPage) ?: context.validateNewPageName(input.newPage, renamed = input.page)

    /**
     * Moves a page back to its name, which the user may have given it outside Kubriko Creator.
     */
    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validatePage(input.page)
        ?: context.screenplay.existingName(input.newPage)?.takeIf { !it.equals(input.page, ignoreCase = true) }?.let { Rejection(CommandProblem.PAGE_TAKEN, input.newPage) }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied =
        context.undoneByFollowing(following(input.page, input.newPage) { from, to -> placesMentioningPage(from, to) }) {
            context.removingFoldersMade(FolderGroup.PAGES, PageNaming.folderOf(input.newPage)) { change(context, input, isFollowed = true) }
        }

    /**
     * The pages linking to the page [from], or showing an image of its own, as they are once they name it [to], as it is
     * called now.
     */
    private suspend fun CommandContext.placesMentioningPage(from: String, to: String) = withContext(ioDispatcher) {
        // An image named after the old page that is there is another one.
        val images = pageImageMoves(to, from).filterNot { File(project.rootDirectory, it.to).exists() }.map { it.reversed() }
        FollowedPlaces(markdown = markdownFollowing(listOf(PathMove(PageNaming.pathOf(from), PageNaming.pathOf(to))) + images))
    }

    override suspend fun restore(context: CommandContext, input: Input): Applied =
        context.removingFoldersMade(FolderGroup.PAGES, PageNaming.folderOf(input.newPage)) { change(context, input, isFollowed = false) }

    /**
     * @param isFollowed Whether the mentions of the page follow it, and its own images with it, rather than only
     *   [Input.imageMoves] being made.
     */
    private suspend fun change(context: CommandContext, input: Input, isFollowed: Boolean): Applied = withContext(context.ioDispatcher) {
        if (context.screenplay.scanExistingName(input.newPage)?.let { it != input.page } == true) {
            return@withContext Applied.failed(Rejection(CommandProblem.PAGE_TAKEN, input.newPage))
        }
        if (!context.screenplay.move(input.page, input.newPage)) return@withContext Applied.failed(Rejection(CommandProblem.PAGE_NOT_MOVED, input.page))
        val imageMoves = context.movePageImages(if (isFollowed) context.pageImageMoves(input.page, input.newPage) else input.imageMoves)
        val applied = Applied(inverse = Invocation(MovePage, Input(input.newPage, input.page, imageMoves.map { it.reversed() })))
        if (isFollowed) context.withMentionsFollowed(listOf(PathMove(PageNaming.pathOf(input.page), PageNaming.pathOf(input.newPage))) + imageMoves, applied) else applied
    }

    /**
     * @param imageMoves The images moving with the page when it is moved back or again, exactly those that moved before.
     */
    @Serializable
    public data class Input(
        @SerialName("page") val page: String,
        @SerialName("newPage") val newPage: String,
        @Transient internal val imageMoves: List<PathMove> = emptyList(),
    )
}
