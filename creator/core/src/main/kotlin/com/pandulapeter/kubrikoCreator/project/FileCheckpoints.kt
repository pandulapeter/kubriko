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
     * since [later] and those at [excluded]. While one can't be put back, the files created since [earlier] stay, since one
     * of them may be all that is left of it (a moved file).
     *
     * @return The paths of the files left alone for any of these reasons.
     */
    @Synchronized
    public fun restore(earlier: FileCheckpoint, later: FileCheckpoint, excluded: Set<String> = emptySet()): List<String> {
        val (restored, left) = earlier.changesUntil(later).partition { path -> path !in excluded && isLeftAsAt(later, path) }
        val (written, created) = restored.partition { it in earlier }
        val failed = written.filterNot { path -> succeeds { write(path, contentFile(earlier.hashes.getValue(path)).readBytes(), replaceable = created) } }
        return left + failed + if (failed.isEmpty()) created.filterNot { path -> succeeds { delete(path) } } else created
    }

    private fun isLeftAsAt(checkpoint: FileCheckpoint, path: String) = try {
        isAsAt(checkpoint, path)
    } catch (_: IOException) {
        false
    }

    private fun succeeds(change: () -> Unit) = try {
        change()
        true
    } catch (_: IOException) {
        false
    }

    /**
     * Writes [content] to [path]. Where the disk ignores letter case, a folder or one of the [replaceable] files there that
     * differs from it only by case gets its name back first.
     */
    private fun write(path: String, content: ByteArray, replaceable: List<String>) {
        if (!isThere(path) && File(rootDirectory, path).exists() && replaceable.none { it.equals(path, ignoreCase = true) }) throw IOException("$path is another file now.")
        var folder = rootDirectory
        path.split('/').forEach { name ->
            val file = File(folder, name)
            val names = folder.list().orEmpty()
            if (name !in names && file.exists()) names.firstOrNull { it.equals(name, ignoreCase = true) }?.let { rename(File(folder, it), file) }
            folder = file
        }
        File(rootDirectory, path).writeBytesAtomically(content)
    }

    /**
     * Renames [file] to [renamed], whose name differs only by letter case, which a single rename may leave as it is.
     */
    private fun rename(file: File, renamed: File) {
        val between = File(file.parentFile, file.name + ATOMIC_WRITE_SUFFIX)
        if (!file.renameTo(between)) throw IOException("${file.name} couldn't be renamed.")
        if (!between.renameTo(renamed)) {
            between.renameTo(file)
            throw IOException("${file.name} couldn't be renamed.")
        }
    }

    private fun delete(path: String) {
        val file = File(rootDirectory, path)
        if (isThere(path) && !file.delete() && file.exists()) throw IOException("$path couldn't be deleted.")
    }

    /**
     * Whether there is a file at [path] spelled exactly so, which [File.exists] doesn't tell where the disk ignores letter case.
     */
    private fun isThere(path: String): Boolean {
        var folder = rootDirectory
        return File(rootDirectory, path).isFile && path.split('/').all { name -> (name in folder.list().orEmpty()).also { folder = File(folder, name) } }
    }

    /**
     * Whether the file at [path] holds what it did at [checkpoint], or is missing as it was then.
     */
    @Synchronized
    public fun isAsAt(checkpoint: FileCheckpoint, path: String): Boolean =
        checkpoint.hashes[path] == if (isThere(path)) hashOf(File(rootDirectory, path).readBytes()) else null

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
