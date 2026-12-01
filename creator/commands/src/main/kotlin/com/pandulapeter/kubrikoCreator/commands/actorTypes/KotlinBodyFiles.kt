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
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.project.withLineBreaksOf
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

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
                if (newPath != oldPath && File(project.rootDirectory, newPath).exists()) return@withContext Rejection(CommandProblem.KOTLIN_BODY_FILE_TAKEN, newPath)
                val text = file.readText()
                val changed = KotlinBodies.withSignature(text, typeName, oldName, signature, renamedParameters)?.withLineBreaksOf(text) ?: return@withContext null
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
