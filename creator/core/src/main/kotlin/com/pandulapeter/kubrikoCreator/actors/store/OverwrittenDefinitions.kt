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

import com.pandulapeter.kubrikoCreator.foundation.writeBytesAtomically
import com.pandulapeter.kubrikoCreator.project.LocalProjectStore
import com.pandulapeter.kubrikoCreator.project.contentHashOf
import com.pandulapeter.kubrikoCreator.project.withUnixLineBreaks
import java.io.File

/**
 * Keeps what a definition file held when a write or a delete takes the place of a change made outside Kubriko Creator that
 * was never read, as one made in the second before the watcher looks. The last [MAXIMUM_COUNT] are kept, numbered, in
 * [FOLDER].
 */
internal class OverwrittenDefinitions(private val rootDirectory: File) {

    /**
     * The hash of what each file held when it was last read or written, or null until the first read, before which nothing
     * is known of any file.
     */
    private var knownHashes: HashMap<File, String>? = null
    private val kept = ArrayList<OverwrittenDefinition>()

    /**
     * Runs [read], which reads every file anew ([onKnown]), forgetting what was known of them unless it fails.
     */
    fun <T> reading(read: () -> T): T {
        val before = knownHashes
        knownHashes = HashMap()
        return try {
            read()
        } catch (exception: Throwable) {
            knownHashes = before
            throw exception
        }
    }

    /**
     * Notes that [file] holds [text], as read from it or written to it.
     */
    fun onKnown(file: File, text: String) {
        knownHashes?.put(file, hashOf(text))
    }

    /**
     * Notes that [file] is now at [newFile], holding what it did.
     */
    fun onMoved(file: File, newFile: File) {
        knownHashes?.run { remove(file)?.let { put(newFile, it) } }
    }

    /**
     * Keeps what [file] holds, if it isn't what it held when last known, nor [replacement], what is about to be written to it
     * (null when it is about to be deleted).
     *
     * @throws java.io.IOException If it can't be kept, so the write has to wait.
     */
    fun keepIfChanged(file: File, replacement: String?) {
        val hashes = knownHashes ?: return
        if (!file.isFile) return
        val content = file.readBytes()
        val hash = hashOf(content.decodeToString())
        if (hash == hashes[file] || (replacement != null && hash == hashOf(replacement))) return
        LocalProjectStore.prepareFolder(rootDirectory)
        val folder = File(rootDirectory, FOLDER)
        val earlier = folder.listFiles().orEmpty().mapNotNull { copy -> copy.name.substringBefore('-').toIntOrNull()?.let { it to copy } }.sortedBy { it.first }
        val number = (earlier.lastOrNull()?.first ?: 0) + 1
        val copy = File(folder, "$number-${file.name}")
        copy.writeBytesAtomically(content)
        earlier.dropLast(MAXIMUM_COUNT - 1).forEach { it.second.delete() }
        // A write that fails after this and is tried again doesn't keep it twice.
        hashes[file] = hash
        kept += OverwrittenDefinition(name = file.nameWithoutExtension, keptPath = "$FOLDER/${copy.name}")
    }

    /**
     * What was kept since the last call.
     */
    fun take(): List<OverwrittenDefinition> = kept.toList().also { kept.clear() }

    private fun hashOf(text: String) = contentHashOf(text.withUnixLineBreaks().encodeToByteArray())

    companion object {
        const val FOLDER = "${LocalProjectStore.FOLDER}/overwritten"
        const val MAXIMUM_COUNT = 20
    }
}

/**
 * A definition whose file changed outside Kubriko Creator without being read before Creator's own change took its place.
 *
 * @param name The type's, the project custom Block's, or the custom Event's.
 * @param keptPath Where what the file held is kept, relative to the project root.
 */
public data class OverwrittenDefinition(
    val name: String,
    val keptPath: String,
)
