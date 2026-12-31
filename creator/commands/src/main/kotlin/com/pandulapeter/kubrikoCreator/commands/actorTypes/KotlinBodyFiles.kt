/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceFiles
import com.pandulapeter.kubrikoCreator.project.withEachLineBreakOf
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files

/**
 * What a change of the custom Block [oldName] (called [newName] after it) does to the files of its Kotlin bodies.
 */
internal sealed interface KotlinBodyFiles {

    /**
     * @param contents The bytes of each file, or null for one moved away, by its path from the project's root.
     */
    data class Changed(val contents: Map<String, ByteArray?>) : KotlinBodyFiles

    data class Refused(val rejection: Rejection) : KotlinBodyFiles
}

/**
 * The type called [name] and the files of the Kotlin bodies of its custom Blocks, which are deleted with it.
 */
internal fun CommandContext.targetsDeletedWithType(name: String): Set<CommandTarget> =
    setOf(CommandTarget.BlockType(name)) + blockTypes?.get(name)?.let(::kotlinBodyPathsOf).orEmpty().map(CommandTarget::File)

/**
 * The paths from the project's root of the files of the Kotlin bodies of [type]'s custom Blocks, whether they are there or not.
 */
private fun CommandContext.kotlinBodyPathsOf(type: BlockTypeDefinition): List<String> {
    val location = blockTypes?.codeLocation ?: return emptyList()
    return type.customBlocks.filter { it.kotlinBody }.map { KotlinBodies.pathOf(location, type.name, checkNotNull(it.name)) }
}

/**
 * Deletes the files of the Kotlin bodies of [type]'s custom Blocks, which would no longer build without its class, after
 * [deleted] took the type away; undoing it brings them back with the type.
 */
internal suspend fun CommandContext.withKotlinBodiesDeleted(type: BlockTypeDefinition, deleted: Applied): Applied {
    val paths = withContext(ioDispatcher) { kotlinBodyPathsOf(type).filter { File(project.rootDirectory, it).isFile } }
    if (paths.isEmpty()) return deleted
    val filesApplied = try {
        ReplaceFiles.apply(this, ReplaceFiles.Input(paths.associateWith { null }))
    } catch (exception: IOException) {
        deleted.inverse?.apply(this)
        return Applied.failed(Rejection(CommandProblem.KOTLIN_BODY_NOT_WRITTEN, paths.last(), exception.message ?: exception.toString()))
    }
    return deleted.copy(inverse = Invocation(CompositeCommand, CompositeCommand.Input(listOfNotNull(deleted.inverse, filesApplied.inverse).map { it.copy(isRestoring = true) })))
}

/**
 * The files of the Kotlin bodies of [type]'s custom Blocks that renaming it to [newName] rewrites, worked out before it is
 * renamed: each declaration's receiver and the generated class's import, and the file renamed after it. As
 * [kotlinBodyFilesAfter] does, a file that is there already refuses the rename, and one that is gone is left.
 */
internal suspend fun CommandContext.kotlinBodyFilesOfRenamedType(type: BlockTypeDefinition, newName: String): KotlinBodyFiles {
    val location = requireBlockTypes.codeLocation ?: return KotlinBodyFiles.Changed(emptyMap())
    val files = LinkedHashMap<String, ByteArray?>()
    val oldImport = "import ${location.packageName}.${ActorTypeCodeGenerator.GENERATED_PACKAGE}.${type.name}"
    val newImport = "import ${location.packageName}.${ActorTypeCodeGenerator.GENERATED_PACKAGE}.$newName"
    type.customBlocks.filter { it.kotlinBody }.forEach { block ->
        val name = checkNotNull(block.name)
        val oldPath = KotlinBodies.pathOf(location, type.name, name)
        val newPath = KotlinBodies.pathOf(location, newName, name)
        val refusal = try {
            withContext(ioDispatcher) {
                val file = File(project.rootDirectory, oldPath).takeIf { it.isFile } ?: return@withContext null
                if (File(project.rootDirectory, newPath).isAnotherFileThan(file)) return@withContext Rejection(CommandProblem.KOTLIN_BODY_FILE_TAKEN, newPath)
                val text = file.readText()
                val changed = (KotlinBodies.withSignature(text, type.name, name, KotlinBodies.signatureOf(newName, name, block.parameters, block.result)) ?: text)
                    .replace(Regex("^" + Regex.escape(oldImport) + "$", RegexOption.MULTILINE), newImport)
                    .withEachLineBreakOf(text)
                files[oldPath] = null
                files[newPath] = changed.toByteArray()
                null
            }
        } catch (exception: IOException) {
            Rejection(CommandProblem.KOTLIN_BODY_NOT_WRITTEN, oldPath, exception.message ?: exception.toString())
        }
        if (refusal != null) return KotlinBodyFiles.Refused(refusal)
    }
    return KotlinBodyFiles.Changed(files)
}

/**
 * The files of the Kotlin bodies of the custom Block [oldName] that a change of [before] into [after] (the declaring
 * types, by name) rewrites, worked out before anything is changed: each declaration made the custom Block's new signature
 * (called [newName]), with its renamed parameters renamed in its body, and its file renamed after it. A rename onto a file
 * that is there already is refused, since the body would no longer be where its name says. A file that is gone, or no
 * longer declares the function as it was, is left to the user, whose code it is.
 */
internal suspend fun CommandContext.kotlinBodyFilesAfter(
    before: Map<String, BlockTypeDefinition>,
    after: Map<String, BlockTypeDefinition>,
    oldName: String,
    newName: String,
): KotlinBodyFiles {
    val location = requireBlockTypes.codeLocation ?: return KotlinBodyFiles.Changed(emptyMap())
    val files = LinkedHashMap<String, ByteArray?>()
    before.forEach { (typeName, type) ->
        val old = type.customBlocks.firstOrNull { it.name == oldName }?.takeIf { it.kotlinBody } ?: return@forEach
        val new = after[typeName]?.customBlocks?.firstOrNull { it.name == newName }?.takeIf { it.kotlinBody } ?: return@forEach
        val signature = KotlinBodies.signatureOf(typeName, newName, new.parameters, new.result)
        if (KotlinBodies.signatureOf(typeName, oldName, old.parameters, old.result) == signature) return@forEach
        val renamedParameters = if (old.parameters.size == new.parameters.size) {
            old.parameters.zip(new.parameters).filter { (was, now) -> was.name != now.name && PropertyKind.of(was) == PropertyKind.of(now) }.associate { (was, now) -> was.name to now.name }
        } else {
            emptyMap()
        }
        val oldPath = KotlinBodies.pathOf(location, typeName, oldName)
        val newPath = KotlinBodies.pathOf(location, typeName, newName)
        val refusal = try {
            withContext(ioDispatcher) {
                val file = File(project.rootDirectory, oldPath).takeIf { it.isFile } ?: return@withContext null
                if (newPath != oldPath && File(project.rootDirectory, newPath).isAnotherFileThan(file)) return@withContext Rejection(CommandProblem.KOTLIN_BODY_FILE_TAKEN, newPath)
                val text = file.readText()
                val changed = KotlinBodies.withSignature(text, typeName, oldName, signature, renamedParameters)?.withEachLineBreakOf(text) ?: return@withContext null
                if (newPath != oldPath) files[oldPath] = null
                files[newPath] = changed.toByteArray()
                null
            }
        } catch (exception: IOException) {
            Rejection(CommandProblem.KOTLIN_BODY_NOT_WRITTEN, oldPath, exception.message ?: exception.toString())
        }
        if (refusal != null) return KotlinBodyFiles.Refused(refusal)
    }
    return KotlinBodyFiles.Changed(files)
}

/**
 * Whether there is a file here that isn't [file]: on a disk ignoring capital letters, a path differing from [file]'s only
 * in them names [file] itself, which a rename differing only in them moves rather than finds in its way.
 */
private fun File.isAnotherFileThan(file: File) = exists() && !Files.isSameFile(toPath(), file.toPath())
