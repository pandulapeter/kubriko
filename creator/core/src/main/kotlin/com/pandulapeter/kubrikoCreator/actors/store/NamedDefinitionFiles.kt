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
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventNaming
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.NameFlaw
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import com.pandulapeter.kubrikoCreator.project.withLineBreaksOf
import kotlinx.serialization.KSerializer
import java.io.File
import java.io.IOException

/**
 * Project-wide definitions kept one file each in [directoryPath], named after the one it holds: the project's own custom
 * Blocks and its custom Events.
 *
 * @param nameOf The name a definition holds, or null if it isn't one of the kind kept here ([notOfKind] says so).
 * @param isValidName Whether a name can be one of the kind's.
 */
internal class NamedDefinitionFiles<T : Any>(
    private val rootDirectory: File,
    private val ownWrites: OwnWrites,
    private val overwritten: OverwrittenDefinitions,
    private val directoryPath: String,
    private val serializer: KSerializer<T>,
    private val nameOf: (T) -> String?,
    private val isValidName: (String) -> Boolean,
    private val notOfKind: String,
) {
    private val directory get() = File(rootDirectory, directoryPath)

    private val known = KnownState<Index<T>>()

    /**
     * What a [read] found, kept up to date by the writes and deletes since it was taken.
     *
     * @param unreadableFiles The files that couldn't be read, which [write], [renameCase], and [delete] leave alone while they
     *   still can't be.
     * @param definitions What memory took from each other file, or wrote to it, for as long as the file can't be opened.
     */
    private class Index<T>(val unreadableFiles: MutableSet<File>, val definitions: MutableMap<File, T>)

    /**
     * Where the definition called [name] is kept.
     */
    private fun fileOf(name: String) = File(directory, "$name.json")

    /**
     * Every definition that can be read, sorted by name, adding the files that can't to [unreadable]: one that isn't of
     * the kind, is named other than its file, holds a name the kind can't have, or shares its name with another (ignoring
     * case), so none of those is loaded. A file that can't be opened is among them, but the definition it held when last
     * known stays, so that it isn't taken from memory while another program holds it.
     *
     * @param texts Given what each file held, or null for one whose definition stays as it was.
     * @throws IOException If the folder can't be listed.
     */
    fun read(unreadable: MutableList<UnreadableBlockTypeFile>, texts: MutableMap<File, String?>): List<T> {
        val found = ArrayList<UnreadableBlockTypeFile>()
        val keptUnopened = HashMap<File, UnreadableBlockTypeFile>()
        val definitions = readInto(found, texts::put) { file, exception ->
            val unopened = UnreadableBlockTypeFile(file.relativeTo(rootDirectory).invariantSeparatorsPath, BlockTypeFileProblem.Unopened(reasonOf(exception)))
            known.current?.definitions?.get(file).also { kept -> if (kept == null) found += unopened else keptUnopened[file] = unopened }
        }
        val index = Index(
            unreadableFiles = found.mapTo(HashSet()) { File(rootDirectory, it.path) },
            definitions = definitions.associateByTo(HashMap()) { fileOf(checkNotNull(nameOf(it))) },
        )
        known.onRead(index)
        unreadable += found
        keptUnopened.filterKeys { it in index.definitions }.forEach { (file, unopened) ->
            texts[file] = null
            unreadable += unopened
        }
        return definitions
    }

    /**
     * Notes that memory now holds what was last [read].
     */
    fun onReadTaken() = known.onTaken()

    /**
     * @param onUnopened Told of a file that can't be opened: what it is taken to hold, or null to leave it out, unless it
     *   throws the exception.
     */
    private fun readInto(
        unreadable: MutableList<UnreadableBlockTypeFile>,
        onText: (File, String) -> Unit = { _, _ -> },
        onUnopened: (File, IOException) -> T? = { _, exception -> throw exception },
    ): List<T> {
        val readable = ProjectTree.filesIn(directory).filter { it.extension == "json" }.sortedBy { it.name }.mapNotNull { file ->
            val path = file.relativeTo(rootDirectory).invariantSeparatorsPath
            val text = try {
                file.readText().also { onText(file, it) }
            } catch (exception: IOException) {
                return@mapNotNull if (file.exists()) onUnopened(file, exception)?.let { path to it } else null
            }
            val definition = try {
                DefinitionJson.decode(serializer, text)
            } catch (exception: Exception) {
                unreadable += UnreadableBlockTypeFile(path, BlockTypeFileProblem.Unparsable(reasonOf(exception)))
                return@mapNotNull null
            }
            val name = nameOf(definition)
            val problem = when {
                name == null -> BlockTypeFileProblem.Unparsable(notOfKind)
                name != file.nameWithoutExtension -> BlockTypeFileProblem.NameMismatch(name)
                NameFlaw.isReservedOnWindows(name) -> BlockTypeFileProblem.NameReservedOnWindows(name)
                !isValidName(name) -> BlockTypeFileProblem.InvalidName(name)
                else -> null
            }
            if (problem != null) unreadable += UnreadableBlockTypeFile(path, problem)
            (path to definition).takeIf { problem == null }
        }
        val pathsByName = readable.groupBy({ checkNotNull(nameOf(it.second)).lowercase() }, { it.first })
        return readable.mapNotNull { (path, definition) ->
            val others = pathsByName.getValue(checkNotNull(nameOf(definition)).lowercase()) - path
            if (others.isEmpty()) {
                definition
            } else {
                unreadable += UnreadableBlockTypeFile(path, BlockTypeFileProblem.DuplicateName(others.sorted()))
                null
            }
        }.sortedBy { nameOf(it) }
    }

    private fun reasonOf(exception: Exception) = exception.message?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim() ?: exception::class.simpleName.orEmpty()

    /**
     * @throws UnreadableDefinitionException If what the file of [definition], called [name], holds can't be read, now either.
     * @throws IOException If it can't be opened or written.
     */
    fun write(name: String, definition: T) {
        val file = fileOf(name)
        requireReadable(file)
        val encoded = DefinitionJson.encode(serializer, definition)
        overwritten.keepIfChanged(file, replacement = encoded)
        file.parentFile.mkdirs()
        ownWrites.noteFound(file)
        file.writeTextAtomically(encoded.withLineBreaksOf(file))
        ownWrites.record(file)
        overwritten.onWritten(file, encoded)
        known.current?.definitions?.put(file, definition)
    }

    /**
     * Reads [file] again if the last [read] taken couldn't read it, since it may have been fixed since.
     *
     * @throws UnreadableDefinitionException If what it holds can't be read now either.
     * @throws IOException If it can't be opened.
     */
    fun requireReadable(file: File) {
        if (!isUnreadable(file)) return
        val problems = ArrayList<UnreadableBlockTypeFile>()
        readInto(problems)
        problems.firstOrNull { File(rootDirectory, it.path).isSameFileAs(file) }?.let { throw UnreadableDefinitionException(it) }
        known.current?.unreadableFiles?.removeAll { it.isSameFileAs(file) }
    }

    private fun isUnreadable(file: File) = known.current?.unreadableFiles.orEmpty().any { it.isSameFileAs(file) }

    /**
     * Moves the file of [oldName] to [newName], which differs from it only in capital letters, unless it is gone or can't be
     * read.
     *
     * @throws IOException If it can't be moved.
     */
    fun renameCase(oldName: String, newName: String) {
        val file = fileOf(oldName)
        if (!file.exists() || isUnreadable(file)) return
        ownWrites.noteFound(file)
        CaseRenames.move(listOf(file to fileOf(newName))) { ownWrites.record(it) }
        overwritten.onMoved(file, fileOf(newName))
        known.current?.definitions?.run { remove(file)?.let { put(fileOf(newName), it) } }
    }

    /**
     * Deletes the file of [name], if there is one, unless it can't be read.
     *
     * @throws IOException If it can't be deleted.
     */
    fun delete(name: String) {
        val file = fileOf(name)
        if (!file.exists() || isUnreadable(file)) return
        overwritten.keepIfChanged(file, replacement = null)
        ownWrites.noteFound(file)
        if (!file.delete() && file.exists()) throw IOException("${file.path} couldn't be deleted.")
        ownWrites.record(file)
        known.current?.definitions?.remove(file)
    }

    companion object {

        /**
         * The files of the project's own custom Blocks, each the Event of one.
         */
        fun projectBlocks(rootDirectory: File, ownWrites: OwnWrites, overwritten: OverwrittenDefinitions) = NamedDefinitionFiles(
            rootDirectory = rootDirectory,
            ownWrites = ownWrites,
            overwritten = overwritten,
            directoryPath = DefinitionPaths.PROJECT_BLOCKS_DIRECTORY,
            serializer = EventDefinition.serializer(),
            nameOf = { block -> block.name?.takeIf { block.type.isCustomBlock } },
            isValidName = CustomBlockNaming::isValid,
            notOfKind = "It isn't a custom Block.",
        )

        /**
         * The files of the project's custom Events.
         */
        fun customEvents(rootDirectory: File, ownWrites: OwnWrites, overwritten: OverwrittenDefinitions) = NamedDefinitionFiles(
            rootDirectory = rootDirectory,
            ownWrites = ownWrites,
            overwritten = overwritten,
            directoryPath = DefinitionPaths.CUSTOM_EVENTS_DIRECTORY,
            serializer = CustomEventDefinition.serializer(),
            nameOf = CustomEventDefinition::name,
            isValidName = CustomEventNaming::isValid,
            notOfKind = "It isn't a custom Event.",
        )
    }
}
