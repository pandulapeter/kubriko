/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.code

import com.pandulapeter.kubrikoCreator.code.CodeFile
import com.pandulapeter.kubrikoCreator.code.FileNaming
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NotATool
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.screenplay.followingMarkdown
import com.pandulapeter.kubrikoCreator.commands.screenplay.withMentionsFollowed
import com.pandulapeter.kubrikoCreator.commands.toRejection
import com.pandulapeter.kubrikoCreator.commands.undoneByFollowing
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.moveWithoutReplacing
import com.pandulapeter.kubrikoCreator.project.ProjectRoot
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.screenplay.PathMove
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import java.io.IOException

/**
 * Moves a file without a list of its own (Kotlin, the build's, or any other), and has the pages mentioning it follow. What is in
 * it stays as it is, so a class keeps its name. Another file naming a Kotlin file as the class it is compiled to, as a build
 * does with where a game starts, isn't Kubriko Creator's to change, so the console says so.
 */
@OptIn(EditorMutation::class)
public object RenameFile : WriteCommand<RenameFile.Input> {
    override val name: String = "rename_file"
    override val inputSerializer: KSerializer<Input> = NotATool("RenameFile")

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.File(input.path)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = setOf(CommandTarget.File(input.path), CommandTarget.File(input.newPath))

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateFile(input.path)
        ?: if (input.newPath == input.path) null else FileNaming.validate(input.newPath, context.knownFolderOf(input.newPath))?.toRejection() ?: context.validateNewFilePath(input.newPath, moved = input.path)

    /**
     * Moves a file back to its path, which the user may have chosen in a way Kubriko Creator wouldn't.
     */
    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateFilePaths(input.path, input.newPath)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied =
        if (input.newPath == input.path) Applied(inverse = null, isUnchanged = true) else context.undoneByFollowing(followingMarkdown(input.path, input.newPath)) { change(context, input, isFollowed = true) }

    override suspend fun restore(context: CommandContext, input: Input): Applied = change(context, input, isFollowed = false)

    private suspend fun change(context: CommandContext, input: Input, isFollowed: Boolean): Applied = withContext(context.ioDispatcher) {
        val file = context.codeFiles.fileOf(input.path)?.takeIf { it.isFile } ?: return@withContext Applied.failed(Rejection(CommandProblem.FILE_MISSING, input.path))
        val target = context.codeFiles.fileOf(input.newPath) ?: return@withContext Applied.failed(Rejection(CommandProblem.FILE_NOT_RENAMED, input.path))
        if (!input.newPath.equals(input.path, ignoreCase = true) && target.exists()) return@withContext Applied.failed(Rejection(CommandProblem.FILE_TAKEN, input.newPath))
        if (isFollowed) context.validateProjectFolderOnDisk(input.newPath)?.let { return@withContext Applied.failed(it) }
        val namers = if (isFollowed) context.filesNamingClassOf(input) else emptyList()
        val isMoved = try {
            ProjectRoot.requirePresent(context.project.rootDirectory)
            context.editing(listOf(input.path, input.newPath)) { file.moveWithoutReplacing(target) }
        } catch (exception: IOException) {
            return@withContext Applied.failed(exception)
        }
        if (!isMoved) return@withContext Applied.failed(Rejection(CommandProblem.FILE_NOT_RENAMED, input.path))
        context.movedFiles.record(input.path, input.newPath)
        context.onFilesChanged()
        namers.forEach { context.report(ConsoleEntry.Status(CommandProblem.FILE_CLASS_NAMED, isError = true, arguments = listOf(it, classNameOf(input.path), classNameOf(input.newPath)))) }
        val applied = Applied(inverse = Invocation(RenameFile, Input(input.newPath, input.path)))
        if (isFollowed) context.withMentionsFollowed(listOf(PathMove(input.path, input.newPath)), applied) else applied
    }

    /**
     * The files beside the Kotlin ones that name the class [input]'s file is compiled to, which is called after the file unless
     * the file says otherwise.
     */
    private fun CommandContext.filesNamingClassOf(input: Input): List<String> {
        val className = classNameOf(input.path)
        if (!input.path.endsWith(KOTLIN_EXTENSION) || className == classNameOf(input.newPath)) return emptyList()
        if ((codeFiles.read(input.path) as? CodeFile.Text)?.text?.contains(CLASS_NAME_ANNOTATION) == true) return emptyList()
        val packageName = scannedResources()?.get(ResourceGroup.KOTLIN)?.firstOrNull { it.relativePath == input.path }?.kotlinPackage.orEmpty()
        val qualifiedName = if (packageName.isEmpty()) className else "$packageName.$className"
        val naming = Regex("(?<![A-Za-z0-9_.])${Regex.escape(qualifiedName)}(?![A-Za-z0-9_])")
        return otherTextFiles().filterValues(naming::containsMatchIn).keys.sorted()
    }

    private fun classNameOf(path: String) = path.substringAfterLast('/').removeSuffix(KOTLIN_EXTENSION).replaceFirstChar { it.uppercaseChar() } + "Kt"

    /**
     * @param path The file, from the project's root.
     * @param newPath Where it is from now on.
     */
    public data class Input(
        val path: String,
        val newPath: String,
    )

    private const val KOTLIN_EXTENSION = ".kt"
    private const val CLASS_NAME_ANNOTATION = "@file:JvmName"
}
