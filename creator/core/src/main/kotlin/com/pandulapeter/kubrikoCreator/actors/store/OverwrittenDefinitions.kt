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
 * Keeps what would be lost otherwise ([keep]): what a definition file held when a write or a delete takes the place of a
 * change made outside Kubriko Creator that was never read, as one made in the second before the watcher looks
 * ([keepIfChanged]), and what a write would have saved that can't be made. The last [MAXIMUM_COUNT] times are kept, numbered,
 * in [FOLDER].
 */
internal class OverwrittenDefinitions(private val rootDirectory: File) {

    /**
     * The hash of what each file held when what is in memory was read from it or written to it, or null until the first
     * read is taken, before which nothing is known of any file.
     */
    private val known = KnownState<HashMap<File, String>>()
    private val kept = ArrayList<OverwrittenDefinition>()

    /**
     * Takes what every file held, by file, as read anew, or null for one that couldn't be opened, of which memory keeps what
     * it held before.
     */
    fun onRead(texts: Map<File, String?>) {
        val hashes = HashMap<File, String>()
        texts.forEach { (file, text) -> (if (text == null) known.current?.get(file) else hashOf(text))?.let { hashes[file] = it } }
        known.onRead(hashes)
    }

    /**
     * Notes that memory now holds what was last read.
     */
    fun onReadTaken() = known.onTaken()

    /**
     * Notes that [text] was written to [file].
     */
    fun onWritten(file: File, text: String) {
        known.current?.put(file, hashOf(text))
    }

    /**
     * Notes that [file] is now at [newFile], holding what it did.
     */
    fun onMoved(file: File, newFile: File) {
        known.current?.run { remove(file)?.let { put(newFile, it) } }
    }

    /**
     * Keeps what [file] holds, if it isn't what it held when last known, nor [replacement], what is about to be written to it
     * (null when it is about to be deleted).
     *
     * @throws java.io.IOException If it can't be kept, so the write has to wait.
     */
    fun keepIfChanged(file: File, replacement: String?) {
        val hashes = known.current ?: return
        if (!file.isFile) return
        val content = file.readBytes()
        val hash = hashOf(content.decodeToString())
        if (hash == hashes[file] || (replacement != null && hash == hashOf(replacement))) return
        val keptPath = keep(listOf(file.name to content)).single()
        // A write that fails after this and is tried again doesn't keep it twice.
        hashes[file] = hash
        kept += OverwrittenDefinition(name = file.nameWithoutExtension, keptPath = keptPath)
    }

    /**
     * Keeps [files], each a name and what it holds, all under one number unless two share a name, and returns where, relative
     * to the project root.
     *
     * @throws java.io.IOException If one can't be kept.
     */
    fun keep(files: List<Pair<String, ByteArray>>): List<String> {
        LocalProjectStore.prepareFolder(rootDirectory)
        val folder = File(rootDirectory, FOLDER)
        val earlier = folder.listFiles().orEmpty().mapNotNull { copy -> copy.name.substringBefore('-').toIntOrNull()?.let { it to copy } }
        var number = (earlier.maxOfOrNull { it.first } ?: 0) + 1
        val paths = files.map { (name, content) ->
            if (File(folder, "$number-$name").exists()) number++
            File(folder, "$number-$name").writeBytesAtomically(content)
            "$FOLDER/$number-$name"
        }
        earlier.forEach { (earlierNumber, copy) -> if (earlierNumber <= number - MAXIMUM_COUNT) copy.delete() }
        return paths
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
