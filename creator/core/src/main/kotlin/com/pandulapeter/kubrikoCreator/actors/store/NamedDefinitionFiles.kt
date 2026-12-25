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

import com.pandulapeter.kubrikoCreator.actors.DefinitionKind
import com.pandulapeter.kubrikoCreator.actors.NameFlaw
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import com.pandulapeter.kubrikoCreator.project.withLineBreaksOf
import java.io.File
import java.io.IOException

/**
 * The files of the project-wide definitions of [kind], one each, named after the one it holds, in the folders the user files
 * them in when the kind has folders.
 */
internal class NamedDefinitionFiles<T : Any>(
    val kind: DefinitionKind<T>,
    private val rootDirectory: File,
    private val ownWrites: OwnWrites,
    private val overwritten: OverwrittenDefinitions,
) {
    private val directory = File(rootDirectory, kind.directory)
    private val serializer get() = kind.serializer
    private val nameOf get() = kind.nameOf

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
     * Where [definition] is kept.
     */
    private fun fileOf(definition: T) = File(rootDirectory, kind.locationOf(definition))

    private fun files() = (if (kind.hasFolders) ProjectTree.walkListable(directory).filter { it.isFile }.toList() else ProjectTree.filesIn(directory))
        .filter { it.extension == "json" }

    /**
     * The files of the definition called [name], in whichever folders, which can be read.
     */
    private fun named(name: String) = (known.current?.definitions?.keys ?: files()).filter { it.nameWithoutExtension == name && it.exists() && !isUnreadable(it) }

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
            definitions = definitions.associateByTo(HashMap(), ::fileOf),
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
        val readable = files().sortedBy { it.name }.mapNotNull { file ->
            val path = file.relativeTo(rootDirectory).invariantSeparatorsPath
            val text = try {
                file.readText().also { onText(file, it) }
            } catch (exception: IOException) {
                return@mapNotNull if (file.exists()) onUnopened(file, exception)?.let { path to it } else null
            }
            val definition = try {
                kind.withFolder(DefinitionJson.decode(serializer, text), folder = file.parentFile.relativeTo(directory).invariantSeparatorsPath)
            } catch (exception: Exception) {
                unreadable += UnreadableBlockTypeFile(path, BlockTypeFileProblem.Unparsable(reasonOf(exception)))
                return@mapNotNull null
            }
            val name = nameOf(definition)
            val problem = when {
                name == null -> BlockTypeFileProblem.Unparsable(kind.notOfKind)
                name != file.nameWithoutExtension -> BlockTypeFileProblem.NameMismatch(name)
                NameFlaw.isReservedOnWindows(name) -> BlockTypeFileProblem.NameReservedOnWindows(name)
                !kind.isValidName(name) -> BlockTypeFileProblem.InvalidName(name)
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
     * Writes [definition], then deletes the other files of its name, those it had in another folder, only once it is written, so
     * a failed write leaves it where it was.
     *
     * @throws UnreadableDefinitionException If what its file holds can't be read, now either.
     * @throws IOException If its file can't be opened or written, or another one can't be deleted.
     */
    fun write(definition: T) {
        val file = fileOf(definition)
        requireReadable(file)
        val encoded = DefinitionJson.encode(serializer, definition)
        overwritten.keepIfChanged(file, replacement = encoded)
        file.parentFile.mkdirs()
        ownWrites.noteFound(file)
        file.writeTextAtomically(encoded.withLineBreaksOf(file))
        ownWrites.record(file)
        overwritten.onWritten(file, encoded)
        known.current?.definitions?.put(file, definition)
        delete(checkNotNull(nameOf(definition)), except = file)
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
     * Moves the file of [oldName] to [newName], which differs from it only in capital letters, in its folder, unless it is gone
     * or can't be read.
     *
     * @throws IOException If it can't be moved.
     */
    fun renameCase(oldName: String, newName: String) {
        val moves = named(oldName).map { it to File(it.parentFile, "$newName.json") }
        moves.forEach { (file, _) -> ownWrites.noteFound(file) }
        CaseRenames.move(moves) { ownWrites.record(it) }
        moves.forEach { (file, newFile) ->
            overwritten.onMoved(file, newFile)
            known.current?.definitions?.run { remove(file)?.let { put(newFile, it) } }
        }
    }

    /**
     * Deletes the file of [name], if there is one, unless it can't be read or is [except] (also when that one names it in
     * another case, as on a file system that ignores case).
     *
     * @throws IOException If it can't be deleted.
     */
    fun delete(name: String, except: File? = null) = named(name).filterNot { it.isSameFileAs(except) }.forEach { file ->
        overwritten.keepIfChanged(file, replacement = null)
        ownWrites.noteFound(file)
        if (!file.delete() && file.exists()) throw IOException("${file.path} couldn't be deleted.")
        ownWrites.record(file)
        known.current?.definitions?.remove(file)
    }
}
