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
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinBodies
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.project.withLineBreaksOf
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The files of the Kotlin bodies of the custom Block [oldName] that a change of [before] (the declaring types, by name)
 * into what the project now holds rewrites: each declaration made the custom Block's new signature (called [newName]),
 * its file renamed after it where no file has the new name yet. A file that is gone, or no longer declares the function
 * as it was, is left to the user, whose code it is.
 *
 * @return The bytes of each file, or null for one moved away, by its path from the project's root.
 */
internal suspend fun CommandContext.kotlinBodyFilesAfter(before: Map<String, BlockTypeDefinition>, oldName: String, newName: String): Map<String, ByteArray?> {
    val location = requireBlockTypes.codeLocation ?: return emptyMap()
    val files = LinkedHashMap<String, ByteArray?>()
    before.forEach { (typeName, type) ->
        val old = type.customBlocks.firstOrNull { it.name == oldName }?.takeIf { it.kotlinBody } ?: return@forEach
        val new = requireBlockTypes[typeName]?.customBlocks?.firstOrNull { it.name == newName }?.takeIf { it.kotlinBody } ?: return@forEach
        val signature = KotlinBodies.signatureOf(typeName, newName, new.parameters, new.result)
        if (KotlinBodies.signatureOf(typeName, oldName, old.parameters, old.result) == signature) return@forEach
        val oldPath = KotlinBodies.pathOf(location, typeName, oldName)
        val newPath = KotlinBodies.pathOf(location, typeName, newName)
        withContext(ioDispatcher) {
            val file = File(project.rootDirectory, oldPath).takeIf { it.isFile } ?: return@withContext
            val text = file.readText()
            val changed = KotlinBodies.withSignature(text, typeName, oldName, signature)?.withLineBreaksOf(text) ?: return@withContext
            if (newPath != oldPath && !File(project.rootDirectory, newPath).exists()) {
                files[oldPath] = null
                files[newPath] = changed.toByteArray()
            } else {
                files[oldPath] = changed.toByteArray()
            }
        }
    }
    return files
}
