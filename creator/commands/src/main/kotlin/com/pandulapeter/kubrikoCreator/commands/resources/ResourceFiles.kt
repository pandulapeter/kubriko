/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.resources

import com.pandulapeter.kubrikoCreator.actors.ResourceAccessors
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.validateFolderToMake
import com.pandulapeter.kubrikoCreator.commands.screenplay.projectPathOf
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.foundation.moveWithoutReplacing
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import java.io.File

/**
 * The files of the game's own resources the last resource scan found, by their paths from `composeResources`, or null
 * if they aren't known: those of the module new resources go to ([isGameResource]), sprites, fonts, sounds, and music,
 * and every other file of `drawable` and `font`, which the game would mix up with one of the same name.
 */
internal fun CommandContext.knownResourcePaths(): List<String>? {
    val resources = scannedResources() ?: return fallbackResourcePaths()
    val module = resourceModuleDirectory()
    return listOf(ResourceGroup.SPRITES, ResourceGroup.FONTS, ResourceGroup.SOUNDS, ResourceGroup.MUSIC)
        .flatMap { resources[it].orEmpty() }
        .filter { isGameResource(it.file, module) }
        .mapNotNull(::pathFromComposeResources)
        .distinct()
}

/**
 * What the scan knows when only its sprites, fonts, and audio are given (as in tests that need no more).
 */
private fun CommandContext.fallbackResourcePaths(): List<String>? {
    val sprites = spriteFiles()?.paths ?: return null
    val audio = audioFiles() ?: return null
    return sprites + fontFiles()?.paths.orEmpty() + audio.sounds + audio.music
}

/**
 * The files of [kind] among the game's own resources ([isGameResource]), by their paths from `composeResources`, as the
 * last resource scan found them (or, without one, as the files given on their own know them), or null if they aren't
 * known: the sprites Actor types can be drawn as and the fonts texts
 * can be drawn in, since the generated code looks them up there.
 */
public fun CommandContext.gameResourcePaths(kind: ResourceKind): List<String>? = if (scannedResources() == null) {
    when (kind) {
        ResourceKind.SPRITE -> spriteFiles()?.paths
        ResourceKind.FONT -> fontFiles()?.paths
        ResourceKind.SOUND -> audioFiles()?.sounds
        ResourceKind.MUSIC -> audioFiles()?.music
    }
} else {
    knownResourcePaths()?.filter { ResourceKind.of(it) == kind }?.sorted()
}

/**
 * Why there's no sprite, font, sound, or music file at [path] to change, or null if there is one, or the files aren't known.
 */
internal fun CommandContext.validateExistingResource(path: String): Rejection? {
    val known = knownResourcePaths()?.filter { ResourceKind.of(it) != null } ?: return null
    return if (ResourceKind.of(path) == null || path !in known) {
        SimilarNames.rejection(LookupProblem.RESOURCE_MISSING, LookupProblem.RESOURCE_MISSING_SIMILAR, path, known, path)
    } else {
        null
    }
}

/**
 * Why [path] can't be a new sprite, font, sound, or music file of the project, as the last resource scan knows them: it names
 * no such file, or one not every platform plays (unless it is [except]'s new name), its name breaks the rules, the game
 * would mix it up with a file there, apart from [except] (the one being renamed), or its folder with another one
 * ([validateFolderToMake]). Reads nothing.
 */
internal fun CommandContext.validateNewResource(path: String, except: String? = null): Rejection? {
    val kind = ResourceKind.of(path)
    if (kind == null || (except == null && path.substringAfterLast('.').lowercase() !in kind.newExtensions)) return Rejection(CommandProblem.RESOURCE_PATH_INVALID, path)
    ResourceKind.validate(path)?.let { return Rejection(it) }
    return if (knownResourcePaths().orEmpty().any { it != except && areMixedUp(it, path) }) Rejection(CommandProblem.RESOURCE_TAKEN, path) else validateAudioFolderToMake(path)
}

private fun CommandContext.validateAudioFolderToMake(path: String): Rejection? =
    ResourceKind.of(path)?.let(FolderGroup::of)?.takeIf { it.isAudio }?.let { validateFolderToMake(it, ResourceKind.audioFolderOf(path)) }

/**
 * Whether the game would mix up the files at [first] and [second]: one path differing only in capital letters, which a
 * Mac or Windows takes for the same file, or two files right in `drawable` (sprites, vector drawables, or any other
 * image) or in `font` with the same resource accessor, which Compose's resources refuse to build.
 */
internal fun areMixedUp(first: String, second: String): Boolean {
    if (first.equals(second, ignoreCase = true)) return true
    val firstAccessor = accessorKeyOf(first) ?: return false
    return accessorKeyOf(second)?.equals(firstAccessor, ignoreCase = true) == true
}

/**
 * The folder and accessor of the file at [path] right in `drawable` or `font`, whose names Compose resources make
 * accessors of, so that only two files of the same folder clash, or null for any other.
 */
private fun accessorKeyOf(path: String): String? = ACCESSOR_FOLDERS.firstNotNullOfOrNull { folder -> ResourceAccessors.accessorOf(path, folder)?.let { "$folder/$it" } }

/**
 * The game's own resource files on disk ([isGameResource]) with their paths from `composeResources`: sprites, fonts,
 * sounds, music, and the other files of `drawable` and `font`. Found on disk, since what the last scan knows may be a second old. Blocks.
 */
internal fun CommandContext.resourceFilesOnDisk(): List<ResourceFile> = File(resourceModuleDirectory(), SOURCES).walkTopDown()
        .filter { it.isFile && isGameResource(it) }
        .mapNotNull { file -> pathFromComposeResources(file.invariantSeparatorsPath)?.let { ResourceFile(it, file) } }
        .toList()

/**
 * A file of the game's own resources, with its [path] from its `composeResources` folder.
 */
internal data class ResourceFile(
    val path: String,
    val file: File,
)

/**
 * The files at [path] among [files] (one per source set that has one).
 */
internal fun List<ResourceFile>.at(path: String): List<File> = filter { it.path == path && ResourceKind.of(it.path) != null }.map { it.file }

/**
 * Whether a file the game would mix up with [path] is among [files], apart from those at [except].
 */
internal fun List<ResourceFile>.isTaken(path: String, except: String? = null): Boolean = any { it.path != except && areMixedUp(it.path, path) }

/**
 * Every file at [path] (one per source set that has one), found on disk. Blocks.
 */
internal fun CommandContext.resourceFilesAt(path: String): List<File> = resourceFilesOnDisk().at(path)

/**
 * The file [file] (at [path] from its `composeResources` folder) becomes at [newPath].
 */
internal fun movedResourceFile(file: File, path: String, newPath: String): File {
    val composeResources = generateSequence(file) { it.parentFile }.drop(path.count { it == '/' } + 1).first()
    return File(composeResources, newPath)
}

/**
 * Whether [file] is one of the game's own resources: in the `composeResources` folder of a source set of the module new
 * resources go to (`src/<source set>/composeResources`), so that a module nested in it, or beside it, whose `Res` is
 * another, is never changed by a command meant for the game's.
 */
internal fun CommandContext.isGameResource(file: File): Boolean = isGameResource(file, resourceModuleDirectory())

private fun isGameResource(file: File, module: File): Boolean {
    val segments = file.absoluteFile.relativeToOrNull(module)?.invariantSeparatorsPath?.split('/') ?: return false
    return segments.size > 3 && segments[0] == SOURCES && segments[2] == ResourceKind.COMPOSE_RESOURCES
}

/**
 * The module the game's own resources are in: the one holding the `composeResources` folder new ones go to.
 */
private fun CommandContext.resourceModuleDirectory(): File = scenes.resourcesDirectory.absoluteFile.parentFile.parentFile.parentFile

/**
 * The `composeResources` folder of each source set of that module that can hold the game's own resources.
 */
internal fun CommandContext.composeResourcesDirectories(): Set<File> =
    File(resourceModuleDirectory(), SOURCES).listFiles().orEmpty().map { File(it, ResourceKind.COMPOSE_RESOURCES) }.filterTo(sortedSetOf()) { it.isDirectory } + scenes.resourcesDirectory.absoluteFile

/**
 * Moves each file of [moved] (pairs of where it was and where it went) back, the last first, saying in the console which
 * couldn't be, since such a file stays where it went while the change reports that nothing changed. Blocks.
 */
internal fun CommandContext.moveBack(moved: List<Pair<File, File>>) {
    moved.asReversed().forEach { (from, to) ->
        if (!to.moveWithoutReplacing(from)) {
            report(ConsoleEntry.Status(CommandProblem.RESOURCE_NOT_MOVED_BACK, isError = true, arguments = listOf(projectPathOf(to), projectPathOf(from))))
        }
    }
}

private fun pathFromComposeResources(resource: ProjectResource) = pathFromComposeResources(resource.relativePath)

private fun pathFromComposeResources(path: String): String? =
    ResourceKind.pathFromComposeResources(path)?.takeIf { ResourceKind.of(it) != null || accessorKeyOf(it) != null }

private val ACCESSOR_FOLDERS = listOf(ResourceKind.DRAWABLE, ResourceKind.FONT_FOLDER)
private const val SOURCES = "src"
