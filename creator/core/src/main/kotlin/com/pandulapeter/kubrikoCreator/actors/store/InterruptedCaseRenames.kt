/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.foundation.moveWithoutReplacing
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.File
import java.io.IOException

/**
 * What a Kubriko Creator that ended between moving the file of a definition renamed only in capital letters
 * ([CaseRenames]) and saving the definition left: a file whose name isn't the one it holds, which couldn't be read.
 */
internal object InterruptedCaseRenames {

    /**
     * Moves each such file in [rootDirectory] back to the name it holds, which the other definitions still use, and the
     * generated class of a type with it, noting both through [record]. One that can't be read or moved stays. Blocks.
     */
    fun undo(rootDirectory: File, generatedDirectory: File, record: (File) -> Unit) {
        BlockTypeKind.entries.flatMap { kind -> filesIn(File(rootDirectory, "${DefinitionPaths.CREATOR_DIRECTORY}/${DefinitionPaths.definitionsFolder(kind)}")) }.forEach { file ->
            val name = nameToGiveBack(file) ?: return@forEach
            val generated = File(generatedDirectory, "${file.nameWithoutExtension}.kt")
            if (move(file, name, record) && generated.isFile) move(generated, name, record)
        }
        DefinitionKinds.all.flatMap { filesIn(File(rootDirectory, it.directory)) }.forEach { file ->
            nameToGiveBack(file)?.let { move(file, it, record) }
        }
    }

    private fun filesIn(folder: File) = try {
        ProjectTree.walkListable(folder).filter { it.isFile && it.extension == "json" }.toList()
    } catch (_: IOException) {
        emptyList()
    }

    /**
     * The name [file]'s definition holds, if it differs from the file's only in capital letters, or null.
     */
    private fun nameToGiveBack(file: File): String? {
        val content = try {
            DefinitionJson.json.parseToJsonElement(file.readText())
        } catch (_: IOException) {
            return null
        } catch (_: SerializationException) {
            return null
        }
        val name = ((content as? JsonObject)?.get("name") as? JsonPrimitive)?.contentOrNull
        return name?.takeIf { it != file.nameWithoutExtension && it.equals(file.nameWithoutExtension, ignoreCase = true) }
    }

    private fun move(file: File, name: String, record: (File) -> Unit): Boolean {
        val target = File(file.parentFile, "$name.${file.extension}")
        return file.moveWithoutReplacing(target).also { isMoved -> if (isMoved) listOf(file, target).forEach(record) }
    }
}
