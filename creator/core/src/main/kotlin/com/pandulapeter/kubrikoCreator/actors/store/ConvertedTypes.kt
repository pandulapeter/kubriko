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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths.CONVERTED_DIRECTORY
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import com.pandulapeter.kubrikoCreator.project.withLineBreaksOf
import java.io.File
import java.io.IOException

/**
 * The Actor types of a project converted to code: each one's class, moved out of the generated code into the user's,
 * and its definition as it was then, in [CONVERTED_DIRECTORY], which the generated code still counts in what it gives
 * the game (the sprites it loads, the sounds, and the plugins' Managers) without generating a class for it.
 */
internal class ConvertedTypes(
    private val rootDirectory: File,
    private val codeLocation: GeneratedCodeLocation,
    private val ownWrites: OwnWrites,
) {
    private val directory get() = File(rootDirectory, CONVERTED_DIRECTORY)

    private val known = KnownState<List<ActorTypeDefinition>>()

    /**
     * Every converted type, as the last [read] taken found them ([onReadTaken]) and [convert] added since.
     */
    val types: List<ActorTypeDefinition> get() = known.current.orEmpty()

    /**
     * Reads every converted type again, adding the files that couldn't be read to [unreadable], which stop the generated
     * code from being written until they are fixed, since leaving their type out would take its sprite or plugins from the
     * game.
     *
     * @throws IOException If the folder can't be listed, or the file of a type that was read before can't be opened.
     */
    fun read(unreadable: MutableList<UnreadableBlockTypeFile>): List<ActorTypeDefinition> {
        val types = ProjectTree.filesIn(directory).filter { it.extension == "json" }.sortedBy { it.name }.mapNotNull { file ->
            val path = file.relativeTo(rootDirectory).invariantSeparatorsPath
            val text = try {
                file.readText()
            } catch (exception: IOException) {
                if (this.types.any { it.name == file.nameWithoutExtension } && file.exists()) throw exception
                if (file.exists()) unreadable += UnreadableBlockTypeFile(path, BlockTypeFileProblem.Unopened(reasonOf(exception)))
                return@mapNotNull null
            }
            try {
                val decoded = DefinitionJson.decode(ActorTypeDefinition.serializer(), text)
                decoded.takeIf { it.name == file.nameWithoutExtension }
                    ?: null.also { unreadable += UnreadableBlockTypeFile(path, BlockTypeFileProblem.NameMismatch(decoded.name)) }
            } catch (exception: Exception) {
                unreadable += UnreadableBlockTypeFile(path, BlockTypeFileProblem.Unparsable(reasonOf(exception)))
                null
            }
        }
        known.onRead(types)
        return types
    }

    /**
     * Notes that memory now holds what was last [read].
     */
    fun onReadTaken() = known.onTaken()

    private fun reasonOf(exception: Exception) = exception.message?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim() ?: exception::class.simpleName.orEmpty()

    /**
     * Where the class of the converted type [name] goes, relative to the project root.
     */
    fun classPath(name: String): String = "${codeLocation.packageDirectory}/$name.kt"

    /**
     * Writes [definition]'s class, [classText], into the project's package as the user's own code, and records
     * [definition] as converted. Its definition file and generated class are left to the caller, which deletes them only
     * once this returned.
     *
     * @throws IOException If a file is already where the class goes, which is never written over, or a write fails, in
     *   which case nothing is left written.
     */
    fun convert(definition: ActorTypeDefinition, classText: String) {
        val classFile = File(rootDirectory, classPath(definition.name))
        if (classFile.exists()) throw IOException("${classPath(definition.name)} already exists, so ${definition.name} isn't written over it.")
        val record = File(directory, "${definition.name}.json")
        classFile.parentFile.mkdirs()
        classFile.writeTextAtomically(classText)
        ownWrites.record(classFile)
        try {
            directory.mkdirs()
            record.writeTextAtomically(DefinitionJson.encode(ActorTypeDefinition.serializer(), definition.withFolder("")).withLineBreaksOf(record))
            ownWrites.record(record)
        } catch (exception: IOException) {
            classFile.delete()
            throw exception
        }
        known.current = (types.filter { it.name != definition.name } + definition).sortedBy { it.name }
    }

    /**
     * Takes back [convert] of the type [name], when what had to follow it failed: its class and its record go.
     */
    fun undo(name: String) {
        listOf(File(rootDirectory, classPath(name)), File(directory, "$name.json")).forEach { file ->
            file.delete()
            ownWrites.record(file)
        }
        known.current = types.filter { it.name != name }
    }
}
