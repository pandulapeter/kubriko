/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import com.pandulapeter.kubrikoCreator.foundation.ATOMIC_WRITE_SUFFIX
import com.pandulapeter.kubrikoCreator.foundation.writeBytesAtomically
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * The project's files as they were at one moment ([FileCheckpoints.take]).
 *
 * @param hashes What each file held, by its path relative to the project's folder.
 * @param ownWritesGeneration Where Kubriko Creator's own writes were then ([OwnWrites.generation]).
 */
public class FileCheckpoint internal constructor(
    internal val hashes: Map<String, String>,
    public val ownWritesGeneration: Long,
) {
    /**
     * Whether there was a file at [path], from the project's root.
     */
    public operator fun contains(path: String): Boolean = path in hashes

    /**
     * The files that differ between this moment and [later], by path.
     */
    public fun changesUntil(later: FileCheckpoint): List<String> = (hashes.keys + later.hashes.keys).filter { hashes[it] != later.hashes[it] }.sorted()
}

/**
 * Keeps the files of the project in [rootDirectory], byte for byte, as they are at some moments, for putting back what
 * changed between two of them, whether or not the project has version control. Each content is kept once, and a file
 * whose size and time are as at the last checkpoint isn't read again. Build and tool folders ([ProjectTree.walk]) and
 * what belongs to this computer alone aren't kept.
 *
 * Every function blocks, and they run one at a time.
 *
 * @param storeDirectory Emptied before the first checkpoint, since those of an earlier session can't be reached any more.
 */
public class FileCheckpoints(
    private val rootDirectory: File,
    private val storeDirectory: File,
    private val ownWrites: OwnWrites = OwnWrites(),
) {
    private val known = HashMap<String, Pair<FileStamp, String>>()
    private var isPrepared = false

    /**
     * Keeps the files as they are now.
     *
     * @throws IOException If one couldn't be read or kept.
     */
    @Synchronized
    public fun take(): FileCheckpoint {
        if (!isPrepared) {
            storeDirectory.deleteRecursively()
            // Kept out of the project's version control by the folder itself, since a project Creator didn't make doesn't ignore it.
            File(storeDirectory, ".gitignore").writeTextAtomically("*\n")
            isPrepared = true
        }
        val generation = ownWrites.generation
        val hashes = HashMap<String, String>()
        ProjectTree.walk(rootDirectory, hiddenDirectory = LOCAL_DIRECTORY).filter { it.isFile && !it.name.endsWith(ATOMIC_WRITE_SUFFIX) }.forEach { file ->
            val path = file.relativeTo(rootDirectory).invariantSeparatorsPath
            val stamp = FileStamp.of(file)
            val hash = known[path]?.takeIf { it.first == stamp }?.second ?: try {
                keep(file.readBytes()).also { known[path] = stamp to it }
            } catch (exception: IOException) {
                // Deleted since the walk found it.
                if (file.exists()) throw exception else return@forEach
            }
            hashes[path] = hash
        }
        known.keys.retainAll(hashes.keys)
        return FileCheckpoint(hashes, generation)
    }

    /**
     * Puts the files that changed between [earlier] and [later] back as they were at [earlier], except those changed again
     * since [later] and those at [excluded].
     *
     * @return The paths of the files left alone for either reason.
     * @throws IOException If a file couldn't be written or deleted.
     */
    @Synchronized
    public fun restore(earlier: FileCheckpoint, later: FileCheckpoint, excluded: Set<String> = emptySet()): List<String> {
        val (restored, left) = earlier.changesUntil(later).partition { path ->
            path !in excluded && isAsAt(later, path)
        }
        restored.forEach { path ->
            val file = File(rootDirectory, path)
            val hash = earlier.hashes[path]
            if (hash != null) file.writeBytesAtomically(contentFile(hash).readBytes()) else if (!file.delete() && file.exists()) throw IOException("$path couldn't be deleted.")
        }
        return left
    }

    /**
     * Whether the file at [path] holds what it did at [checkpoint], or is missing as it was then.
     */
    @Synchronized
    public fun isAsAt(checkpoint: FileCheckpoint, path: String): Boolean {
        val file = File(rootDirectory, path)
        return checkpoint.hashes[path] == if (file.isFile) hashOf(file.readBytes()) else null
    }

    /**
     * What the file at [path] held at [checkpoint], or null if there was none.
     */
    @Synchronized
    public fun contentAt(checkpoint: FileCheckpoint, path: String): ByteArray? = checkpoint.hashes[path]?.let { contentFile(it).readBytes() }

    private fun keep(content: ByteArray): String {
        val hash = hashOf(content)
        val file = contentFile(hash)
        if (!file.exists()) file.writeBytesAtomically(content)
        return hash
    }

    private fun contentFile(hash: String) = File(storeDirectory, "${hash.take(2)}/$hash")

    private fun hashOf(content: ByteArray) = MessageDigest.getInstance("SHA-256").digest(content).joinToString("") { "%02x".format(it) }

    private companion object {
        const val LOCAL_DIRECTORY = ".kubriko/local"
    }
}
