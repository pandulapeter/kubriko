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
import com.pandulapeter.kubrikoCreator.foundation.moveWithoutReplacing
import com.pandulapeter.kubrikoCreator.foundation.nameBeforeInterruptedRename
import com.pandulapeter.kubrikoCreator.foundation.writeBytesAtomically
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The project's files as they were at one moment ([FileCheckpoints.take]), whose contents are kept until it is released
 * ([FileCheckpoints.release]).
 *
 * @param hashes What each file held, by its path relative to the project's folder.
 * @param order Tells which of two checkpoints was taken later: the one with the higher number.
 * @param ownWritesGeneration Where Kubriko Creator's own writes were then ([OwnWrites.generation]).
 * @param isForComparing Whether it holds no contents ([forComparing]).
 * @param unread The files and folders that were there but couldn't be read, by path, with the size and time of each file
 *   where those could: what they held isn't known, so nothing there counts as changed, and nothing there is put back.
 * @param runConfigurations What IntelliJ's run configurations held that no other parameter knows of ([RunConfigurationHashes]).
 */
public class FileCheckpoint internal constructor(
    internal val hashes: Map<String, String>,
    public val order: Long,
    public val ownWritesGeneration: Long,
    internal val isForComparing: Boolean = false,
    internal val unread: Map<String, FileStamp?> = emptyMap(),
    internal val runConfigurations: Map<String, String> = emptyMap(),
) {
    internal val isReleased = AtomicBoolean(false)

    /**
     * A copy that only compares: it holds no contents, so it is never released, and nothing can be put back from it or
     * read at it. For a holder that only compares, so that releasing a checkpoint never frees what another holder reads.
     */
    public fun forComparing(): FileCheckpoint = FileCheckpoint(hashes, order, ownWritesGeneration, isForComparing = true, unread = unread, runConfigurations = runConfigurations)

    /**
     * The files and folders that were there but couldn't be read, by their paths from the project's root, which [paths]
     * leaves out.
     */
    public val unreadPaths: Set<String> get() = unread.keys

    /**
     * The [unreadPaths] whose size and time couldn't be read either, folders above all, so that nothing tells whether what
     * is there changed.
     */
    public val unknownPaths: Set<String> get() = unread.filterValues { it == null }.keys

    /**
     * The files and folders that couldn't be read at this moment or at [later] and aren't as they were in between, by path:
     * all but those that could be read at neither, with the same size and time as far as those could. Together with [later]'s
     * [unknownPaths], they are what [changesUntil] can't tell about.
     */
    public fun unreadChangesUntil(later: FileCheckpoint): List<String> =
        (unread.keys + later.unread.keys).filter { it !in unread || it !in later.unread || unread[it] != later.unread[it] }.sorted()

    /**
     * The files in IntelliJ's own folder whose run configurations differ between this moment and [later], by path. Only what a
     * build runs with is compared, so these are never put back, and [changesUntil] leaves them out.
     */
    public fun runConfigurationChangesUntil(later: FileCheckpoint): List<String> =
        (runConfigurations.keys + later.runConfigurations.keys).filter { runConfigurations[it] != later.runConfigurations[it] }.sorted()

    private fun isUnread(path: String) = unread.keys.any { path == it || path.startsWith("$it/") }

    /**
     * The files there were, by their paths from the project's root.
     */
    public val paths: Set<String> get() = hashes.keys

    /**
     * Whether there was a file at [path], from the project's root.
     */
    public operator fun contains(path: String): Boolean = path in hashes

    /**
     * The files that differ between this moment and [later], by path, but those that couldn't be read at either.
     */
    public fun changesUntil(later: FileCheckpoint): List<String> =
        (hashes.keys + later.hashes.keys).filter { path -> hashes[path] != later.hashes[path] && !isUnread(path) && !later.isUnread(path) }.sorted()
}

/**
 * Keeps the files of the project in [rootDirectory], byte for byte, as they are at some moments, for putting back what
 * changed between two of them, whether or not the project has version control. Each content is kept once, and a file
 * whose size and time are as at the last checkpoint isn't read again ([Known]). Build and tool folders
 * ([ProjectTree.walkWithStamps]) and what belongs to this computer alone aren't kept.
 *
 * Every function blocks, and they run one at a time, except [release]. A content is deleted once no checkpoint holding it
 * is held any longer. Only comparing moments keeps nothing ([takeForComparing]).
 *
 * @param storeDirectory Emptied before the first checkpoint, since those of an earlier session can't be reached any more.
 * @param currentTimeMillis Tells which files' times are still to come.
 * @param readFile Reads what a file of the project holds.
 * @param writeFile Writes a content to a file in one step, forced to the disk when durable, which only what is put back into
 *   the project is.
 */
public class FileCheckpoints(
    private val rootDirectory: File,
    private val storeDirectory: File,
    private val ownWrites: OwnWrites = OwnWrites(),
    private val currentTimeMillis: () -> Long = System::currentTimeMillis,
    private val readFile: (File) -> ByteArray = File::readBytes,
    private val writeFile: (file: File, content: ByteArray, isDurable: Boolean) -> Unit = { file, content, isDurable -> file.writeBytesAtomically(content, isDurable = isDurable) },
) {
    /**
     * What each file held when its content was last kept, by path.
     */
    private val known = HashMap<String, Known>()

    /**
     * As [known], for the files last read only for comparing, whose contents aren't kept.
     */
    private val compared = HashMap<String, Known>()
    private var isPrepared = false
    private var takenCount = 0L

    /**
     * How many checkpoints not released hold each content, by its hash.
     */
    private val holderCounts = HashMap<String, Int>()

    /**
     * The contents no checkpoint holds, deleted once [known] no longer names them either.
     */
    private val unheld = HashSet<String>()
    private val released = ConcurrentLinkedQueue<FileCheckpoint>()

    /**
     * Keeps the files as they are now, noting those that can't be read ([FileCheckpoint.unread]): undoing back to this
     * checkpoint would delete them otherwise.
     *
     * @throws IOException If one couldn't be kept, or the project's folder can't be listed or is gone: undoing back to a
     *   checkpoint of a missing folder, which holds no files, would delete the whole project once the folder is back.
     */
    @Synchronized
    public fun take(): FileCheckpoint {
        ProjectRoot.requirePresent(rootDirectory)
        if (!isPrepared) {
            storeDirectory.deleteRecursively()
            // Kept out of the project's version control by the folder itself, since a project Creator didn't make doesn't ignore it.
            File(storeDirectory, ".gitignore").writeTextAtomically("*\n")
            isPrepared = true
        }
        deleteReleased()
        val generation = ownWrites.generation
        var walk = Walk(isKeeping = true, currentTimeMillis())
        try {
            walkInto(walk)
            if (walk.isMoving) {
                unheld += walk.hashes.values.filter { it !in holderCounts }
                walk = Walk(isKeeping = true, currentTimeMillis())
                walkInto(walk)
            }
            // A folder that went away during the walk ends it early rather than failing it.
            ProjectRoot.requirePresent(rootDirectory)
        } catch (exception: IOException) {
            unheld += walk.hashes.values.filter { it !in holderCounts }
            throw exception
        }
        val hashes = walk.hashes
        known.keys.retainAll(hashes.keys)
        hashes.values.forEach { hash ->
            holderCounts[hash] = (holderCounts[hash] ?: 0) + 1
            unheld -= hash
        }
        return FileCheckpoint(hashes, order = ++takenCount, generation, unread = walk.unread, runConfigurations = RunConfigurationHashes.of(rootDirectory))
    }

    /**
     * The files as they are now, only to be compared with another moment ([FileCheckpoint.forComparing]). Writes nothing, so
     * it needs no room on the disk.
     *
     * @throws IOException If the project's folder can't be listed or is gone.
     */
    @Synchronized
    public fun takeForComparing(): FileCheckpoint {
        ProjectRoot.requirePresent(rootDirectory)
        val generation = ownWrites.generation
        var walk = Walk(isKeeping = false, currentTimeMillis())
        walkInto(walk)
        if (walk.isMoving) {
            walk = Walk(isKeeping = false, currentTimeMillis())
            walkInto(walk)
        }
        ProjectRoot.requirePresent(rootDirectory)
        compared.keys.retainAll(walk.hashes.keys)
        return FileCheckpoint(walk.hashes, order = ++takenCount, generation, isForComparing = true, unread = walk.unread, runConfigurations = RunConfigurationHashes.of(rootDirectory))
    }

    /**
     * What a file held when it was read ([hashOf]), which it holds as long as its size and time stay as they were then, but for
     * a change made in the same moment that time names.
     *
     * @param isDatedAhead Whether that moment was still to come, as it is after a computer's clock was set back or an archive
     *   from another one was unpacked: nothing is changed at it until then.
     */
    private class Known(val stamp: FileStamp, val hash: String, val isDatedAhead: Boolean)

    /**
     * What a file read as [known] holds if its size and time are now as at [stamp], or null if that can't be told without
     * reading it.
     */
    private fun hashOf(known: Known?, stamp: FileStamp) = known?.takeIf { it.stamp == stamp && (!it.isDatedAhead || isAhead(stamp)) }?.hash

    /**
     * Whether the time of [stamp] is still to come, so that no change made by now has it.
     */
    private fun isAhead(stamp: FileStamp) = stamp.lastModified > currentTimeMillis() + TIME_PRECISION_IN_MILLISECONDS

    /**
     * What a walk of the project found.
     *
     * @param isKeeping Whether what the files hold is kept too, rather than only its hash taken.
     */
    private class Walk(val isKeeping: Boolean, val startedAt: Long) {
        val hashes = HashMap<String, String>()
        val unread = HashMap<String, FileStamp?>()

        /**
         * Whether a file was gone when the walk reached it, or was halfway through a rename that changes the case of a name
         * ([nameBeforeInterruptedRename]), so that another walk may find it under its name.
         */
        var isMoving = false
    }

    /**
     * Files still halfway through a rename are kept under the name they had, as [InterruptedWrites] would give it back.
     */
    private fun walkInto(walk: Walk) {
        val renaming = ArrayList<Pair<String, FileStamp>>()
        ProjectTree.walkWithStamps(
            root = rootDirectory,
            hiddenDirectory = LOCAL_DIRECTORY,
            onUnread = { path, exception -> if (path.isEmpty()) throw exception else walk.unread[pathBeforeRename(path)] = null },
            onVanished = { path -> if (!isUnfinishedWrite(path)) walk.isMoving = true },
        ) { path, stamp ->
            when {
                isUnfinishedWrite(path) -> Unit
                ATOMIC_WRITE_SUFFIX in path && pathBeforeRename(path) != path -> renaming += path to stamp
                else -> keepFile(path, File(rootDirectory, path), stamp, walk)
            }
        }
        if (renaming.isEmpty()) return
        walk.isMoving = true
        val found = (walk.hashes.keys + walk.unread.keys).mapTo(HashSet()) { it.lowercase() }
        renaming.forEach { (path, stamp) ->
            pathBeforeRename(path).let { name -> if (name.lowercase() !in found) keepFile(name, File(rootDirectory, path), stamp, walk) }
        }
    }

    /**
     * Notes what [file], the one at [path], holds in [walk].
     */
    private fun keepFile(path: String, file: File, stamp: FileStamp, walk: Walk) {
        val knownHash = hashOf(known[path], stamp) ?: if (walk.isKeeping) null else hashOf(compared[path], stamp)
        if (knownHash != null) {
            walk.hashes[path] = knownHash
            return
        }
        val content = try {
            readFile(file)
        } catch (_: IOException) {
            if (file.exists()) walk.unread[path] = stamp else walk.isMoving = true
            return
        }
        val hash = if (walk.isKeeping) keep(content) else contentHashOf(content)
        walk.hashes[path] = hash
        val read = if (walk.isKeeping) known else compared
        val isDatedAhead = isAhead(stamp)
        if (isDatedAhead || stamp.lastModified < walk.startedAt - TIME_PRECISION_IN_MILLISECONDS) read[path] = Known(stamp, hash, isDatedAhead) else read -= path
    }

    private fun isUnfinishedWrite(path: String) = path.endsWith(ATOMIC_WRITE_SUFFIX) && nameBeforeInterruptedRename(path.substringAfterLast('/')) == null

    /**
     * [path] with the file or folder in it that is halfway through a rename called as before it.
     */
    private fun pathBeforeRename(path: String) = if (ATOMIC_WRITE_SUFFIX in path) path.split('/').joinToString("/") { nameBeforeInterruptedRename(it) ?: it } else path

    /**
     * Whether a checkpoint holds the file at [path], absolute or from the project's root, once it is there: not one outside
     * the project, nor one in a folder the walk leaves out, whose changes no comparison shows. Blocks.
     */
    public fun covers(path: String): Boolean {
        val file = File(path).let { if (it.isAbsolute) it else File(rootDirectory, path) }
        // The walk follows links, so a file is held under the path that leads through them too.
        if (".." !in file.invariantSeparatorsPath.split('/') && isWalked(rootDirectory.absoluteFile, file.absoluteFile)) return true
        return try {
            isWalked(rootDirectory.canonicalFile, file.canonicalFile)
        } catch (_: IOException) {
            false
        }
    }

    private fun isWalked(root: File, file: File): Boolean {
        if (!file.startsWith(root)) return false
        val path = file.relativeTo(root).invariantSeparatorsPath
        return !path.startsWith("$LOCAL_DIRECTORY/", ignoreCase = true) && !ProjectTree.leavesOut(path.split('/').dropLast(1))
    }

    /**
     * Lets go of [checkpoint]'s contents, which the next [take] deletes unless another checkpoint holds them. Doesn't wait
     * for a [take] that runs, and does nothing the second time, or for a copy that only compares.
     */
    public fun release(checkpoint: FileCheckpoint) {
        if (!checkpoint.isForComparing && checkpoint.isReleased.compareAndSet(false, true)) released += checkpoint
    }

    /**
     * Deletes the contents the released checkpoints held that no other one holds, except those [known] names, which the next
     * walk takes again without reading their files.
     */
    private fun deleteReleased() {
        while (true) {
            val checkpoint = released.poll() ?: break
            checkpoint.hashes.values.forEach { hash ->
                val count = holderCounts[hash] ?: return@forEach
                if (count > 1) {
                    holderCounts[hash] = count - 1
                } else {
                    holderCounts -= hash
                    unheld += hash
                }
            }
        }
        if (unheld.isEmpty()) return
        val stillKnown = known.values.mapTo(HashSet()) { it.hash }
        unheld.removeAll { hash -> hash !in stillKnown && contentFile(hash).let { !it.exists() || it.delete() } }
    }

    /**
     * Puts the files that changed between [earlier] and [later] back as they were at [earlier], except those changed again
     * since [later] and those at [excluded]. While one can't be put back, the files created since [earlier] stay, since one
     * of them may be all that is left of it (a moved file).
     *
     * @param isUsers Whether what a file held at [earlier] was the user's own rather than an agent's, by its path, which the
     *   files put back are noted as ([OwnWrites.recordPutBack]).
     * @return The paths of the files left alone for any of these reasons, and of those that couldn't be read at one of the two
     *   moments and may have changed ([FileCheckpoint.unreadChangesUntil]).
     * @throws ProjectFolderGoneException If the project's folder is gone, before anything is put back.
     * @throws IllegalArgumentException If [earlier] only compares ([FileCheckpoint.forComparing]).
     */
    @Synchronized
    public fun restore(earlier: FileCheckpoint, later: FileCheckpoint, excluded: Set<String> = emptySet(), isUsers: (path: String) -> Boolean = { true }): List<String> {
        require(!earlier.isForComparing) { "A checkpoint for comparing holds nothing to put back." }
        ProjectRoot.requirePresent(rootDirectory)
        val (restored, left) = earlier.changesUntil(later).partition { path -> path !in excluded && isLeftAsAt(later, path) }
        val (written, created) = restored.partition { it in earlier }
        val failed = written.filterNot { path -> succeeds { write(path, contentFile(earlier.hashes.getValue(path)).readBytes(), replaceable = created) } }
        val kept = failed + if (failed.isEmpty()) created.filterNot { path -> succeeds { delete(path) } } else created
        (restored - kept.toSet()).forEach { path -> ownWrites.recordPutBack(File(rootDirectory, path), isUsers(path)) }
        return left + kept + earlier.unreadChangesUntil(later)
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
        writeFile(File(rootDirectory, path), content, true)
    }

    /**
     * Renames [file] to [renamed], whose name differs only by letter case, which a single rename may leave as it is.
     */
    private fun rename(file: File, renamed: File) {
        if (!file.moveWithoutReplacing(renamed)) throw IOException("${file.name} couldn't be renamed.")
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
        checkpoint.hashes[path] == if (isThere(path)) contentHashOf(File(rootDirectory, path).readBytes()) else null

    /**
     * What the file at [path] held at [checkpoint], or null if there was none.
     *
     * @throws IllegalArgumentException If [checkpoint] only compares ([FileCheckpoint.forComparing]).
     */
    @Synchronized
    public fun contentAt(checkpoint: FileCheckpoint, path: String): ByteArray? {
        require(!checkpoint.isForComparing) { "A checkpoint for comparing holds no contents." }
        return checkpoint.hashes[path]?.let { contentFile(it).readBytes() }
    }

    private fun keep(content: ByteArray): String {
        val hash = contentHashOf(content)
        val file = contentFile(hash)
        if (!file.exists()) writeFile(file, content, false)
        return hash
    }

    private fun contentFile(hash: String) = File(storeDirectory, "${hash.take(2)}/$hash")

    private companion object {
        const val LOCAL_DIRECTORY = ".kubriko/local"

        /**
         * How far apart two writes may be and still leave a file with the same time, on the coarsest file system (exFAT). A
         * file written this shortly before it was read is read again the next time.
         */
        const val TIME_PRECISION_IN_MILLISECONDS = 2_000L
    }
}
