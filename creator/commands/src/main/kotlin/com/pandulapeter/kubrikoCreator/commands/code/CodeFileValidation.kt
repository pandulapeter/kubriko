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

import com.pandulapeter.kubrikoCreator.actors.FolderPaths
import com.pandulapeter.kubrikoCreator.actors.withParents
import com.pandulapeter.kubrikoCreator.code.CodeLanguage
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.folders.folderSpelledOtherwise
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.project.ResourceScanner
import java.io.File

/**
 * Why there is nothing at [path] to rename or delete as far as the last resource scan knows, or null if there is, or it isn't
 * known.
 */
internal fun CommandContext.validateFile(path: String): Rejection? = when {
    codeFiles.fileOf(path) == null -> Rejection(CommandProblem.FILE_MISSING, path)
    scannedResources()?.values?.any { resources -> resources.any { it.relativePath == path } } == false -> Rejection(CommandProblem.FILE_MISSING, path)
    else -> null
}

/**
 * Why no file can be put at [path] by what the last resource scan found there, other than [moved], or null if one can.
 */
internal fun CommandContext.validateFreeFilePath(path: String, moved: String? = null): Rejection? = when {
    codeFiles.fileOf(path) == null -> Rejection(CommandProblem.CODE_UNREADABLE, path)
    scannedResources().orEmpty().values.any { resources -> resources.any { it.relativePath.equals(path, ignoreCase = true) && it.relativePath != moved } } -> Rejection(CommandProblem.FILE_TAKEN, path)
    else -> null
}

/**
 * Why no new file can be put at [path], or [moved] be moved there: [validateFreeFilePath], or [validateProjectFolderToMake].
 */
internal fun CommandContext.validateNewFilePath(path: String, moved: String? = null): Rejection? = validateFreeFilePath(path, moved) ?: validateProjectFolderToMake(path)

/**
 * Why the folder of the new file or document at [path] can't be made, if it isn't there, by those the last resource scan found
 * something in: [folderSpelledOtherwise]. A file isn't moved there either when it is all its folder holds, since macOS and
 * Windows would leave the folder's name as it is.
 */
internal fun CommandContext.validateProjectFolderToMake(path: String): Rejection? {
    val paths = scannedResources().orEmpty().values.flatMap { resources -> resources.map { it.relativePath } } + documents.paths()
    return folderSpelledOtherwise(FolderPaths.parentOf(path), paths.mapTo(HashSet(), FolderPaths::parentOf).withParents())
}

/**
 * [validateProjectFolderToMake] by the folders on the disk, which a change asks before it is made: those holding nothing the last
 * resource scan knows are there too. Blocks, listing the folders [path] leads through.
 */
internal fun CommandContext.validateProjectFolderOnDisk(path: String): Rejection? {
    val folder = FolderPaths.parentOf(path).ifEmpty { return null }
    val beside = setOf(folder).withParents().flatMapTo(HashSet()) { wanted ->
        val parent = FolderPaths.parentOf(wanted)
        File(project.rootDirectory, parent).listFiles().orEmpty().filter { it.isDirectory }.map { FolderPaths.child(parent, it.name) }
    }
    return folderSpelledOtherwise(folder, beside)
}

/**
 * The folder nearest to the file at [path] that the last resource scan found something in, or an empty string for the
 * project's own.
 */
internal fun CommandContext.knownFolderOf(path: String): String {
    val paths = scannedResources().orEmpty().values.flatMap { resources -> resources.map { it.relativePath } }
    return generateSequence(path.substringBeforeLast('/', "")) { it.substringBeforeLast('/', "") }.first { folder -> folder.isEmpty() || paths.any { it.startsWith("$folder/") } }
}

/**
 * Why nothing can be at one of [paths] whatever is there now, or null: all an undo step asks before it looks at the disk, since
 * the last resource scan may be from before the change it undoes.
 */
internal fun CommandContext.validateFilePaths(vararg paths: String): Rejection? =
    paths.firstOrNull { codeFiles.fileOf(it) == null }?.let { Rejection(CommandProblem.CODE_UNREADABLE, it) }

/**
 * The project's text files that are neither Kotlin nor in a list of their own, such as those of its build, by their paths from
 * the project's root, leaving out one that can't be read, and Kubriko Creator's own. Reads the disk, but none again that is as
 * it was.
 */
internal fun CommandContext.otherTextFiles(): Map<String, String> = otherTexts.read(
    (scannedResources() ?: ResourceScanner.scan(project.rootDirectory))[ResourceGroup.OTHER].orEmpty()
        .map { it.relativePath }
        .filter { CodeLanguage.of(it) != null && blockTypes?.codeLocation?.isGenerated(it) != true },
)
