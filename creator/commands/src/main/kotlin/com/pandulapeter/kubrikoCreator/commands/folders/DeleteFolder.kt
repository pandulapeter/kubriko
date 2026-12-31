/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.folders

import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.DeletingCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.validateDeletingActorTypes
import com.pandulapeter.kubrikoCreator.commands.asOneStep
import com.pandulapeter.kubrikoCreator.commands.deleteWithUsages
import com.pandulapeter.kubrikoCreator.commands.withUsagesFirst
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@OptIn(EditorMutation::class)
public object DeleteFolder : DeletingCommand<DeleteFolder.Input> {
    override val name: String = "delete_folder"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun subject(input: Input): RelationSubject.Folder = RelationSubject.Folder(input.group, input.path)

    override fun target(context: CommandContext, input: Input): CommandTarget = context.folderTarget(input.group, input.path)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = when {
        !input.keepsContents -> context.folderTargets(input.group, input.path)
        input.group.hasVirtualFolders -> setOf(target(context, input)) + context.orphanEntriesDelete(input.group, input.path)?.targets(context).orEmpty()
        else -> setOf(target(context, input))
    }

    override fun validate(context: CommandContext, input: Input): Rejection? = when {
        input.keepsContents -> when {
            input.group.folderedKind != null && context.blockTypes == null -> Rejection(CommandProblem.NO_ACTOR_TYPES)
            !input.group.isAudio && context.itemsOf(input.group).any { (_, folder) -> FolderPaths.isWithin(folder, input.path) } ->
                Rejection(CommandProblem.FOLDER_NOT_EMPTY, input.path)
            else -> null
        }
        else -> context.validateFolder(input.group, input.path) ?: when {
            input.path.isEmpty() -> Rejection(CommandProblem.FOLDER_TOP)
            input.group != FolderGroup.ACTOR_TYPES -> null
            else -> context.validateDeletingActorTypes(context.contentsOf(subject(input)).filterIsInstance<RelationSubject.Type>())
        }
    }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        if (input.keepsContents) return deleteEmpty(context, input, isRestoring = false)
        val contents = context.contentsOf(subject(input))
        context.refreshFolders(input.group)
        val folders = (context.foldersOf(input.group).filter { FolderPaths.isWithin(it, input.path) } + input.path)
            .distinct()
            .sortedByDescending { it.count { character -> character == '/' } }
            .map { Invocation(DeleteFolder, Input(input.group, it, keepsContents = true)) }
        val contentUsages = context.contentUsagesOf(subject(input), contents)
        return context.deleteWithUsages(contents, context.contentDeletesOf(subject(input), contents) + folders).withUsagesFirst(contentUsages)
    }

    /**
     * Leaves a folder with another one in it, which is someone else's, as undoing took those Kubriko Creator made in it first.
     */
    override suspend fun restore(context: CommandContext, input: Input): Applied =
        if (input.keepsContents) deleteEmpty(context, input, isRestoring = true) else apply(context, input)

    private suspend fun deleteEmpty(context: CommandContext, input: Input, isRestoring: Boolean): Applied {
        if (input.group.isAudio && withContext(context.ioDispatcher) { context.holdsAudioOnDisk(input.path) }) {
            return Applied.failed(Rejection(CommandProblem.FOLDER_NOT_EMPTY, input.path))
        }
        if (input.group.hasVirtualFolders) {
            context.orphanEntriesDelete(input.group, input.path)?.let { orphans ->
                return CompositeCommand.apply(context, CompositeCommand.Input(listOf(orphans, Invocation(DeleteFolder, input, isRestoring = isRestoring))))
            }
        }
        context.refreshFolders(input.group)
        val inside = context.knownFoldersOf(input.group).filter { it != input.path && FolderPaths.isWithin(it, input.path) }.sortedBy { it.length }
        if (isRestoring && inside.isNotEmpty()) return Applied(inverse = Invocation(CreateFolder, CreateFolder.Input(input.group, input.path)))
        val folders = listOf(input.path) + inside
        folders.asReversed().forEach { context.deleteFolder(input.group, it) }
        return Applied(inverse = asOneStep(folders.map { Invocation(CreateFolder, CreateFolder.Input(input.group, it)) }))
    }

    /**
     * @param keepsContents Whether it deletes only the folder and the folders in it, and only once nothing else is in
     *   them: the last parts of the delete, once their contents are gone, and what undoes a folder's creation. An
     *   audio folder's sounds and music are looked for on disk while it is applied, since the deletes before it in
     *   the same step leave the last resource scan behind. A
     *   folder already gone (one that held only types, which leaves none in memory) is deleted all the same, since
     *   its directory may still be on disk.
     */
    @Serializable
    public data class Input(
        @SerialName("group") val group: FolderGroup,
        @SerialName("path") val path: String,
        @Transient val keepsContents: Boolean = false,
    )
}
