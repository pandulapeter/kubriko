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

import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/**
 * The files of the project's own custom Blocks, in [DefinitionPaths.PROJECT_BLOCKS_DIRECTORY], each the Event of one,
 * named after it.
 */
internal class ProjectBlockFiles(
    private val rootDirectory: File,
    private val ownWrites: OwnWrites,
    private val json: Json,
) {
    private val directory get() = File(rootDirectory, DefinitionPaths.PROJECT_BLOCKS_DIRECTORY)

    /**
     * Every project custom Block that can be read, sorted by name, adding the files that can't to [unreadable]: one that
     * isn't a custom Block's Event, is named other than its file, can't be a function's name, or shares its name with
     * another (ignoring case), so none of those is loaded.
     */
    fun read(unreadable: MutableList<UnreadableBlockTypeFile>): List<EventDefinition> {
        val readable = directory.listFiles().orEmpty().filter { it.isFile && it.extension == "json" }.sortedBy { it.name }.mapNotNull { file ->
            val path = file.relativeTo(rootDirectory).invariantSeparatorsPath
            val block = try {
                json.decodeFromString(EventDefinition.serializer(), file.readText())
            } catch (exception: Exception) {
                unreadable += UnreadableBlockTypeFile(path, BlockTypeFileProblem.Unparsable(exception.message?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim().orEmpty()))
                return@mapNotNull null
            }
            val name = block.name
            val problem = when {
                !block.type.isCustomBlock || name == null -> BlockTypeFileProblem.Unparsable(NOT_A_CUSTOM_BLOCK)
                name != file.nameWithoutExtension -> BlockTypeFileProblem.NameMismatch(name)
                !CustomBlockNaming.isValid(name) -> BlockTypeFileProblem.InvalidName(name)
                else -> null
            }
            if (problem != null) unreadable += UnreadableBlockTypeFile(path, problem)
            (path to block).takeIf { problem == null }
        }
        val pathsByName = readable.groupBy({ checkNotNull(it.second.name).lowercase() }, { it.first })
        return readable.mapNotNull { (path, block) ->
            val others = pathsByName.getValue(checkNotNull(block.name).lowercase()) - path
            if (others.isEmpty()) {
                block
            } else {
                unreadable += UnreadableBlockTypeFile(path, BlockTypeFileProblem.DuplicateName(others.sorted()))
                null
            }
        }.sortedBy { it.name }
    }

    fun write(file: File, block: EventDefinition) {
        file.parentFile.mkdirs()
        file.writeTextAtomically(json.encodeToString(EventDefinition.serializer(), block) + "\n")
        ownWrites.record(file)
    }

    fun delete(file: File) {
        if (!file.exists()) return
        if (!file.delete() && file.exists()) throw IOException("${file.path} couldn't be deleted.")
        ownWrites.record(file)
    }

    private companion object {
        const val NOT_A_CUSTOM_BLOCK = "It isn't a custom Block."
    }
}
