/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.screenplay

import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.moveWithoutReplacing
import com.pandulapeter.kubrikoCreator.foundation.writeBytesAtomically
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectRoot
import com.pandulapeter.kubrikoCreator.project.ResourceScanner
import com.pandulapeter.kubrikoCreator.project.withEachLineBreakOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.io.IOException

/**
 * The project's Markdown files that aren't pages (`ResourceGroup.DOCUMENTS`), by their paths from the project's root
 * ([DocumentNaming]), which belong to the user. The paths are known from the last resource scan ([refresh]) and Kubriko
 * Creator's own writes, so validating reads nothing; every other call blocks, so it runs off the main thread, and acts on
 * the files as they are, since the user changes them too.
 */
public class DocumentStore(
    private val rootDirectory: File,
    private val ownWrites: OwnWrites = OwnWrites(),
    private val movedFiles: MovedFiles = MovedFiles(),
) {
    @Volatile
    private var knownPaths: List<String> = emptyList()
    private val ownChanges = ArrayList<OwnChange>()
    private val pathsLock = Any()
    private val _revision = MutableStateFlow(0)
    private val _structureRevision = MutableStateFlow(0)

    /**
     * Raised by every write, by [onChangedOutside], and by a [refresh] that changed the paths, so that what shows a
     * document reads it again, or closes it once it is gone.
     */
    public val revision: StateFlow<Int> = _revision.asStateFlow()

    /**
     * Raised whenever Kubriko Creator created, deleted, or moved a document, which the watcher never reports, so that the
     * resource tree is scanned again.
     */
    public val structureRevision: StateFlow<Int> = _structureRevision.asStateFlow()

    /**
     * Every document's path as last known, sorted.
     */
    public fun paths(): List<String> = knownPaths

    public fun isKnown(path: String): Boolean = path in knownPaths

    /**
     * Takes the paths a resource scan found, raising [revision] if they changed. Kubriko Creator's own creations, deletes,
     * and moves after [scannedAt] (the [OwnWrites.generation] when the scan started), which a scan that started before
     * them can't know of, are kept on top of them.
     */
    public fun refresh(paths: List<String>, scannedAt: Long = ownWrites.generation) {
        val isChanged = synchronized(pathsLock) {
            ownChanges.removeAll { it.generation <= scannedAt }
            val current = ownChanges.fold(paths.toSet()) { known, change -> if (change.exists) known + change.path else known - change.path }.sorted()
            (knownPaths != current).also { knownPaths = current }
        }
        if (isChanged) _revision.update { it + 1 }
    }

    /**
     * The text of the document at [path], or null if there is no such file or it isn't UTF-8 text, which writing it
     * back would change.
     */
    public fun read(path: String): String? {
        val file = fileOf(path).takeIf { it.isFile } ?: return null
        return try {
            file.readUtf8Text()
        } catch (_: IOException) {
            null
        }
    }

    /**
     * The bytes of the document at [path], whatever they are, or null if there is no such file: what deleting a
     * document keeps.
     */
    public fun readBytes(path: String): ByteArray? = fileOf(path).takeIf { it.isFile }?.readBytes()

    /**
     * Creates the document at [path] with [text] as it is, and the folders it needs.
     *
     * @return Whether it was created: never over a file that is there, whatever its case.
     */
    @EditorMutation
    public fun create(path: String, text: String): Boolean = restore(path, text.toByteArray())

    /**
     * Writes the deleted document at [path] back with the [bytes] it had, and the folders it needs.
     *
     * @return Whether it was written: never over a file that is there, whatever its case.
     */
    @EditorMutation
    public fun restore(path: String, bytes: ByteArray): Boolean {
        ProjectRoot.requirePresent(rootDirectory)
        val file = fileOf(path)
        if (file.exists()) return false
        file.parentFile?.mkdirs()
        file.writeBytesAtomically(bytes)
        ownWrites.record(file)
        movedFiles.forget(path)
        updatePaths(OwnChange(ownWrites.generation, path, exists = true))
        return true
    }

    /**
     * Writes the document at [path] with [text], keeping the line break each line of the file has; refuses a document
     * that isn't UTF-8 text, which would be replaced rather than edited.
     *
     * @param isExact Whether [text] is written with the line breaks it has, as putting back what the document held is.
     */
    @EditorMutation
    public fun write(path: String, text: String, isExact: Boolean = false) {
        ProjectRoot.requirePresent(rootDirectory)
        val file = fileOf(path)
        val previous = if (file.isFile) file.readUtf8Text() ?: throw IOException("${file.path} isn't UTF-8 text.") else null
        file.writeTextAtomically(if (previous == null || isExact) text else text.withEachLineBreakOf(previous))
        ownWrites.record(file)
        movedFiles.forget(path)
        _revision.update { it + 1 }
    }

    /**
     * Deletes the document at [path], leaving its folder.
     */
    @EditorMutation
    public fun delete(path: String) {
        ProjectRoot.requirePresent(rootDirectory)
        val file = fileOf(path)
        if (!file.delete() && file.exists()) throw IOException("${file.path} couldn't be deleted.")
        ownWrites.record(file)
        updatePaths(OwnChange(ownWrites.generation, path, exists = false))
    }

    /**
     * Moves the file at [from] to [to] (both from the project's root, so into or out of the screenplay too), creating
     * the folders [to] needs, and never over a file that is there, unless it is the same file (only the case of its name
     * changes on macOS or Windows).
     *
     * @return Whether it was moved: Windows refuses to move a file another program has open.
     */
    @EditorMutation
    public fun move(from: String, to: String): Boolean {
        ProjectRoot.requirePresent(rootDirectory)
        val source = fileOf(from)
        val target = fileOf(to)
        if (!source.moveWithoutReplacing(target)) return false
        ownWrites.record(source)
        ownWrites.record(target)
        movedFiles.record(from, to)
        val generation = ownWrites.generation
        updatePaths(listOfNotNull(OwnChange(generation, from, exists = false), OwnChange(generation, to, exists = true).takeIf { ResourceScanner.isDocument(to) }))
        return true
    }

    /**
     * Follows a document changed outside Kubriko Creator.
     */
    public fun onChangedOutside() {
        _revision.update { it + 1 }
    }

    public fun fileOf(path: String): File = File(rootDirectory, path)

    private fun updatePaths(change: OwnChange) = updatePaths(listOf(change))

    private fun updatePaths(changes: List<OwnChange>) {
        synchronized(pathsLock) {
            ownChanges += changes
            knownPaths = changes.fold(knownPaths.toSet()) { known, change -> if (change.exists) known + change.path else known - change.path }.sorted()
        }
        _revision.update { it + 1 }
        _structureRevision.update { it + 1 }
    }

    /**
     * A document Kubriko Creator created ([exists]) or deleted at [path], recorded as [OwnWrites.generation] was then.
     */
    private class OwnChange(val generation: Long, val path: String, val exists: Boolean)
}
