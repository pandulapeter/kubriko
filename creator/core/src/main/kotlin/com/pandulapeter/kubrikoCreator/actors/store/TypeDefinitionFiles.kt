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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeNaming
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths.CREATOR_DIRECTORY
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths.definitionPath
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths.definitionsFolder
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import com.pandulapeter.kubrikoCreator.project.withLineBreaksOf
import java.io.File
import java.io.IOException

/**
 * The definition files of the Actor types and Manager types, in the folders the user files the types in. Every function
 * blocks, and [BlockTypeStore] calls them one at a time.
 */
internal class TypeDefinitionFiles(
    private val rootDirectory: File,
    private val ownWrites: OwnWrites,
    private val overwritten: OverwrittenDefinitions,
) {

    private val known = KnownState<Index>()

    /**
     * What a [read] found, kept up to date by the writes and deletes since it was taken. Until then, they walk the
     * definitions folder.
     */
    private class Index {

        /**
         * The files that couldn't be read, which [write] and [delete] leave alone while they still can't be.
         */
        val unreadableFiles = HashSet<File>()

        /**
         * What memory took from each file, or wrote to it, for as long as the file can't be opened.
         */
        val definitions = HashMap<File, BlockTypeDefinition>()

        /**
         * The files of each kind by name.
         */
        val filesByName = BlockTypeKind.entries.associateWith { HashMap<String, MutableSet<File>>() }
    }

    private val unreadableFiles: Set<File> get() = known.current?.unreadableFiles.orEmpty()

    fun directory(kind: BlockTypeKind) = File(rootDirectory, "$CREATOR_DIRECTORY/${definitionsFolder(kind)}")

    /**
     * Every folder in the [directory] of [kind], by its path in it.
     */
    fun folders(kind: BlockTypeKind): Set<String> = ProjectTree.walkListable(directory(kind))
        .filter { it.isDirectory && it != directory(kind) }
        .mapTo(sortedSetOf()) { it.relativeTo(directory(kind)).invariantSeparatorsPath }

    /**
     * Every type that can be read, adding the files that can't, or that share their name with another, to [unreadable]. A
     * file that can't be opened is among those, but the type it held when last known stays, so that it isn't taken from
     * memory while another program holds it.
     *
     * @param texts Given what each file held, or null for one whose type stays as it was.
     * @throws IOException If a folder can't be listed.
     */
    fun read(unreadable: MutableList<UnreadableBlockTypeFile>, texts: MutableMap<File, String?>): List<BlockTypeDefinition> {
        val found = ArrayList<UnreadableBlockTypeFile>()
        val readable = ArrayList<Pair<String, BlockTypeDefinition>>()
        val keptUnopened = HashMap<String, BlockTypeFileProblem>()
        val index = Index()
        BlockTypeKind.entries.forEach { kind ->
            val filesByName = index.filesByName.getValue(kind)
            files(kind).forEach { file ->
                val path = file.relativeTo(rootDirectory).invariantSeparatorsPath
                val content = try {
                    contentOf(kind, file) { texts[file] = it }
                } catch (exception: IOException) {
                    if (!file.exists()) return@forEach
                    val problem = BlockTypeFileProblem.Unopened(reasonOf(exception))
                    known.current?.definitions?.get(file)?.let { definition ->
                        keptUnopened[path] = problem
                        Content.Readable(definition)
                    } ?: Content.Unreadable(problem)
                }
                filesByName.getOrPut(file.nameWithoutExtension) { HashSet() } += file
                when (content) {
                    is Content.Readable -> readable += path to content.definition
                    is Content.Unreadable -> found += UnreadableBlockTypeFile(path, content.problem)
                }
            }
        }
        val pathsByName = readable.groupBy({ it.second.name.lowercase() }, { it.first })
        val types = readable.mapNotNull { (path, definition) ->
            val paths = pathsByName.getValue(definition.name.lowercase())
            if (paths.size == 1) {
                index.definitions[File(rootDirectory, path)] = definition
                definition
            } else {
                found += UnreadableBlockTypeFile(path, BlockTypeFileProblem.DuplicateName((paths - path).sorted()))
                null
            }
        }
        found.mapTo(index.unreadableFiles) { File(rootDirectory, it.path) }
        known.onRead(index)
        unreadable += found
        keptUnopened.filterKeys { File(rootDirectory, it) in index.definitions }.forEach { (path, problem) ->
            texts[File(rootDirectory, path)] = null
            unreadable += UnreadableBlockTypeFile(path, problem)
        }
        return types
    }

    /**
     * Notes that memory now holds what was last [read].
     */
    fun onReadTaken() = known.onTaken()

    /**
     * Writes [definition], then deletes the other files of its name and kind, only once it is written, so a failed write
     * leaves the type where it was.
     *
     * @throws UnreadableDefinitionException If what its file holds can't be read, now either.
     * @throws IOException If its file can't be opened or written, or another one can't be deleted.
     */
    fun write(definition: BlockTypeDefinition) {
        val encoded = DefinitionJson.encode(definition)
        val file = File(rootDirectory, definitionPath(definition))
        requireReadable(file)
        overwritten.keepIfChanged(file, replacement = encoded)
        file.parentFile.mkdirs()
        ownWrites.noteFound(file)
        file.writeTextAtomically(encoded.withLineBreaksOf(file))
        ownWrites.record(file)
        overwritten.onWritten(file, encoded)
        known.current?.run {
            definitions[file] = definition
            filesByName.getValue(definition.kind).getOrPut(definition.name) { HashSet() } += file
        }
        delete(definition.kind, definition.name, except = file)
    }

    /**
     * The files of the type [name] of [kind], in whichever folders.
     */
    fun named(kind: BlockTypeKind, name: String): Set<File> = when (val index = known.current) {
        null -> files(kind).filterTo(HashSet()) { it.nameWithoutExtension == name }
        else -> index.filesByName.getValue(kind)[name].orEmpty()
    }

    /**
     * Deletes the readable definition files of [name] and [kind] other than [except] (also when one names it in another
     * case, as on a file system that ignores case), keeping the index in step.
     *
     * @throws IOException If one of them is still there (a file another program holds open).
     */
    fun delete(kind: BlockTypeKind, name: String, except: File? = null) {
        tryDeleting(kind, name, except).firstOrNull()?.let { throw it }
    }

    /**
     * Deletes what [delete] does, and returns why for each of the files that are still there.
     */
    fun tryDeleting(kind: BlockTypeKind, name: String, except: File? = null): List<IOException> {
        val failures = ArrayList<IOException>()
        val attempted = named(kind, name).filter { it !in unreadableFiles && !it.isSameFileAs(except) }.onEach { file ->
            try {
                overwritten.keepIfChanged(file, replacement = null)
                ownWrites.noteFound(file)
                file.delete()
                ownWrites.record(file)
                if (file.exists()) failures += IOException("${file.path} couldn't be deleted.")
            } catch (exception: IOException) {
                failures += exception
            }
        }
        known.current?.let { index ->
            val gone = attempted.filterTo(HashSet()) { !it.exists() }
            index.definitions -= gone
            val filesByName = index.filesByName.getValue(kind)
            filesByName[name]?.let { files ->
                files -= gone
                if (files.isEmpty()) filesByName.remove(name)
            }
        }
        return failures
    }

    /**
     * Where each readable file of the type [oldName] of [kind] goes when it is renamed to [newName].
     */
    fun movesTo(kind: BlockTypeKind, oldName: String, newName: String): List<Pair<File, File>> =
        named(kind, oldName).filter { it !in unreadableFiles && it.exists() }.map { it to File(it.parentFile, "$newName.json") }

    /**
     * Brings what is known of the files in step with the [moves] made for the rename of [oldName] to [newName].
     */
    fun onMoved(kind: BlockTypeKind, oldName: String, newName: String, moves: List<Pair<File, File>>) {
        moves.forEach { (file, newFile) -> overwritten.onMoved(file, newFile) }
        val index = known.current ?: return
        moves.forEach { (file, newFile) -> index.definitions.remove(file)?.let { index.definitions[newFile] = it } }
        val filesByName = index.filesByName.getValue(kind)
        filesByName.remove(oldName)
        if (moves.isNotEmpty()) filesByName.getOrPut(newName) { HashSet() } += moves.map { it.second }
    }

    private fun files(kind: BlockTypeKind) = ProjectTree.walkListable(directory(kind)).filter { it.isFile && it.extension == "json" }.toList()

    /**
     * Reads [file] again if the last [read] taken couldn't read it, since it may have been fixed since.
     *
     * @throws UnreadableDefinitionException If what it holds can't be read now either.
     * @throws IOException If it can't be opened.
     */
    fun requireReadable(file: File) = unreadableFiles.filter { it.isSameFileAs(file) }.forEach { unreadable ->
        problemOf(BlockTypeKind.entries.first { unreadable.startsWith(directory(it)) }, unreadable)?.let { throw UnreadableDefinitionException(UnreadableBlockTypeFile(unreadable.relativeTo(rootDirectory).invariantSeparatorsPath, it)) }
        known.current?.unreadableFiles?.remove(unreadable)
    }

    /**
     * Why [file] can't be read now, or null if it can be or is gone.
     */
    private fun problemOf(kind: BlockTypeKind, file: File): BlockTypeFileProblem? {
        if (!file.exists()) return null
        val content = contentOf(kind, file)
        if (content is Content.Unreadable) return content.problem
        return BlockTypeKind.entries.flatMap(::files)
            .filter { it.nameWithoutExtension.equals(file.nameWithoutExtension, ignoreCase = true) && !it.isSameFileAs(file) }
            .takeIf { it.isNotEmpty() }
            ?.let { others -> BlockTypeFileProblem.DuplicateName(others.map { it.relativeTo(rootDirectory).invariantSeparatorsPath }.sorted()) }
    }

    /**
     * What a definition file holds, looked at on its own.
     */
    private sealed interface Content {
        class Readable(val definition: BlockTypeDefinition) : Content

        class Unreadable(val problem: BlockTypeFileProblem) : Content
    }

    /**
     * @throws IOException If [file] can't be opened, which says nothing of what it holds.
     */
    private fun contentOf(kind: BlockTypeKind, file: File, onText: (String) -> Unit = {}): Content {
        val text = file.readText().also(onText)
        val definition = try {
            decode(kind, text).withFolder(folderOf(kind, file))
        } catch (exception: Exception) {
            return Content.Unreadable(BlockTypeFileProblem.Unparsable(reasonOf(exception)))
        }
        val problem = when {
            definition.name != file.nameWithoutExtension -> BlockTypeFileProblem.NameMismatch(definition.name)
            !BlockTypeNaming.isWellFormed(definition.name) -> BlockTypeFileProblem.InvalidName(definition.name)
            BlockTypeNaming.isReserved(definition.name, kind) -> BlockTypeFileProblem.ReservedName(definition.name)
            else -> invalidPropertyNameOf(definition)?.let(BlockTypeFileProblem::InvalidPropertyName)
        }
        return problem?.let(Content::Unreadable) ?: Content.Readable(definition)
    }

    private fun decode(kind: BlockTypeKind, text: String): BlockTypeDefinition = when (kind) {
        BlockTypeKind.ACTOR -> DefinitionJson.decode(ActorTypeDefinition.serializer(), text)
        BlockTypeKind.MANAGER -> DefinitionJson.decode(ManagerTypeDefinition.serializer(), text)
    }

    /**
     * The first of the type's own Properties whose name can't be one among the others (a name listed twice counts as
     * taken), or null. Inherited Properties are left to the commands, since a child may repeat one to change its value.
     */
    private fun invalidPropertyNameOf(definition: BlockTypeDefinition): String? {
        val names = definition.properties.map { it.name }
        return names.firstOrNull { name -> PropertyNaming.validate(name, names - name, definition.kind) != null }
    }

    private fun folderOf(kind: BlockTypeKind, file: File) = file.parentFile.relativeTo(directory(kind)).invariantSeparatorsPath

    private fun reasonOf(exception: Throwable) = exception.message?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim() ?: exception::class.simpleName.orEmpty()
}
