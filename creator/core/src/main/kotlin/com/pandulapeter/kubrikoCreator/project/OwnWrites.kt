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

import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

/**
 * The files Kubriko Creator itself wrote or deleted in a project, as they were right after, so that [ProjectWatcher]
 * doesn't take Creator's own changes for someone else's and reload what Creator already has in memory. A file changed
 * again since counts as changed elsewhere.
 *
 * Each write is also kept with who made it ([writer]), so that undoing an assistant's turn can leave what someone else
 * changed meanwhile as they left it. What Creator finds in a file it is about to change ([noteFound]) is kept too, since
 * its write then holds what someone else put there.
 */
public class OwnWrites {
    private val stamps = ConcurrentHashMap<File, FileStamp>()
    private val writes = ConcurrentHashMap<File, Map<String, Long>>()
    private val found = ConcurrentHashMap<File, Map<String, Long>>()
    private val recordCount = AtomicLong()
    private val listeners = CopyOnWriteArrayList<(File) -> Unit>()
    private val threadWriters = ThreadLocal<Set<String>?>()

    /**
     * Who makes the writes from now on: the ID of an assistant's conversation, [USER], [OUTSIDE_CLIENT], or null for
     * Kubriko Creator's own background work. Set while a change holds the change lock, so no other change writes
     * meanwhile; a write inside [writingAs] is attributed as that says instead.
     */
    @Volatile
    public var writer: String? = null

    /**
     * Raised by every [record], so that a [ProjectSnapshot] taken before one of Creator's own writes can be told apart.
     */
    public val generation: Long get() = recordCount.get()

    /**
     * Who the writes made on this thread right now are by: those [writingAs] names, or else [writer].
     */
    public fun currentWriters(): Set<String> = threadWriters.get() ?: setOfNotNull(writer)

    /**
     * Runs [write], blocking, attributing the writes it makes on this thread to [writers] (none: Creator's background
     * work), whoever [writer] names meanwhile: how a write queued by one change and made later, while another change
     * may hold the lock, is attributed to the change that queued it.
     */
    public fun <T> writingAs(writers: Set<String>, write: () -> T): T {
        val previous = threadWriters.get()
        threadWriters.set(writers)
        try {
            return write()
        } finally {
            if (previous == null) threadWriters.remove() else threadWriters.set(previous)
        }
    }

    /**
     * Notes that Creator just wrote or deleted [file], for [writers] (none: Creator's background work).
     */
    public fun record(file: File, writers: Set<String> = currentWriters()) {
        val key = file.absoluteFile
        stamps[key] = FileStamp.of(file)
        val recorded = recordCount.incrementAndGet()
        writes.merge(key, writers.ifEmpty { setOf(CREATOR) }.associateWith { recorded }) { old, new -> old + new }
        listeners.forEach { it(key) }
    }

    /**
     * Notes what [file] holds unless Creator left it so, called right before Creator changes, moves, or deletes it: what
     * someone else wrote there may go on in what Creator writes ([foundSince]). Reads the file only then.
     */
    public fun noteFound(file: File) {
        val key = file.absoluteFile
        val stamp = FileStamp.of(file)
        if (stamp == FileStamp.MISSING || stamps[key] == stamp) return
        val hash = try {
            contentHashOf(file.readBytes())
        } catch (_: IOException) {
            UNREADABLE
        }
        found.merge(key, mapOf(hash to recordCount.incrementAndGet())) { old, new -> old + new }
    }

    /**
     * The files Creator changed since [checkpoint] that held something neither Creator nor anyone before [checkpoint]
     * wrote ([noteFound]), by their paths from [rootDirectory].
     */
    public fun foundSince(checkpoint: FileCheckpoint, rootDirectory: File): Set<String> {
        val root = rootDirectory.absoluteFile
        return found.mapNotNullTo(HashSet()) { (file, contents) ->
            val path = file.relativeTo(root).invariantSeparatorsPath
            path.takeIf { contents.any { (hash, generation) -> generation > checkpoint.ownWritesGeneration && hash != checkpoint.hashes[path] } }
        }
    }

    /**
     * The files [record] noted since [generation] was the newest.
     */
    public fun writtenSince(generation: Long): Set<File> = writersSince(generation).keys

    /**
     * Who wrote each file [record] noted since [generation] was the newest: [CREATOR] for Creator's background work.
     */
    public fun writersSince(generation: Long): Map<File, Set<String>> = buildMap {
        writes.forEach { (file, byWriter) ->
            val writers = byWriter.filterValues { it > generation }.keys
            if (writers.isNotEmpty()) put(file, writers)
        }
    }

    /**
     * Calls [listener] with every file [record] notes from now on, on the thread that wrote it: how what reads files
     * Creator writes through more than one store hears of all of them, since the watcher doesn't report Creator's own.
     */
    public fun addListener(listener: (File) -> Unit) {
        listeners += listener
    }

    /**
     * Whether [file] is as Creator last wrote or deleted it, judging by its length and modification time: false for one
     * Creator never wrote, and for one changed since by anyone else.
     */
    public fun isAsLastWritten(file: File): Boolean = isOwn(file, FileStamp.of(file))

    /**
     * Whether [file] is as Creator left it, judging by [stamp], its state now.
     */
    internal fun isOwn(file: File, stamp: FileStamp) = stamps[file.absoluteFile] == stamp

    public companion object {
        /**
         * The [writer] of the changes the user makes.
         */
        public const val USER: String = "user"

        /**
         * The [writer] of the changes AI clients outside Kubriko Creator make through its MCP server.
         */
        public const val OUTSIDE_CLIENT: String = "outside-client"

        /**
         * Who [writersSince] says wrote what Creator wrote by itself, for no one ([writer] null).
         */
        public const val CREATOR: String = "creator"

        /**
         * Stands for a content [noteFound] couldn't read, which is no file's hash.
         */
        private const val UNREADABLE = ""
    }
}
