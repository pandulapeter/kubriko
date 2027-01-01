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
    private val records = ConcurrentHashMap<File, Record>()

    /**
     * How Creator last left each file, those the watcher still reports ([recordEdit]) included.
     */
    private val left = ConcurrentHashMap<File, FileStamp>()

    /**
     * Who wrote each file and when, by its absolute path rather than its [File], which is the same in any capitals on Windows:
     * a file renamed only in them was written under both its names.
     */
    private val writes = ConcurrentHashMap<String, Map<String, Long>>()

    /**
     * What Creator found in each file and when, by its absolute path like [writes].
     */
    private val found = ConcurrentHashMap<String, Map<String, Long>>()
    private val recordCount = AtomicLong()

    /**
     * What [generation] was after the last write made for anyone but the user or Creator itself.
     */
    private val lastOthersWrite = AtomicLong()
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
     * Raised by everything noted, so that a [ProjectSnapshot] taken before one of Creator's own writes can be told apart.
     * Whatever raised it was noted by the time this returns, which a snapshot taken from then on goes by.
     */
    @get:Synchronized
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
     * What someone else does to it before this returns, microseconds after the write, counts as Creator's.
     */
    public fun record(file: File, writers: Set<String> = currentWriters()) {
        val key = file.absoluteFile
        val stamp = FileStamp.of(file)
        synchronized(this) { records[key] = Record(key, stamp, attribute(key, stamp, writers)) }
        listeners.forEach { it(key) }
    }

    /**
     * Notes that [file] was just put back or deleted by what reads the types again right after, such as a discard, and
     * leaves the rest to [ProjectWatcher]: its next look reports [file] whatever it finds, even nothing, since someone else
     * may have removed it by then, when no look has ever seen it.
     */
    @Synchronized
    public fun recordForWatcher(file: File) {
        recordForWatcher(file.absoluteFile, recordCount.incrementAndGet())
    }

    private fun recordForWatcher(key: File, generation: Long) {
        records[key] = Record(key, stamp = null, generation)
    }

    /**
     * Notes who left [key] at [stamp], and returns the [generation] that made.
     */
    @Synchronized
    private fun attribute(key: File, stamp: FileStamp, writers: Set<String>): Long {
        left[key] = stamp
        val recorded = recordCount.incrementAndGet()
        if (writers.any { it != USER && it != CREATOR }) lastOthersWrite.accumulateAndGet(recorded) { last, new -> maxOf(last, new) }
        writes.merge(key.path, writers.ifEmpty { setOf(CREATOR) }.associateWith { recorded }) { old, new -> old + new }
        return recorded
    }

    /**
     * Runs [edit], blocking, which changes some of [files] in place, and notes those it changed (also when it fails
     * halfway) for [writers], with what it found in them ([noteFound]). Unlike the files given to [record], [ProjectWatcher]
     * still reports these, for the files Creator reads again only because the watcher says so (the build's). One renamed only
     * in capitals counts as changed under both its names.
     */
    public fun <T> editing(files: Collection<File>, writers: Set<String> = currentWriters(), edit: () -> T): T {
        files.filter(::isNamedSo).forEach(::noteFound)
        val before = files.map { it to stampByNameOf(it) }
        try {
            return edit()
        } finally {
            before.forEach { (file, stamp) -> if (stampByNameOf(file) != stamp) attribute(file.absoluteFile, FileStamp.of(file), writers) }
        }
    }

    /**
     * The stamp of [file], missing too where only a file of the same name in other capitals is there, which macOS and Windows
     * take for it.
     */
    private fun stampByNameOf(file: File) = if (isNamedSo(file)) FileStamp.of(file) else FileStamp.MISSING

    private fun isNamedSo(file: File) = file.absoluteFile.parentFile?.list()?.contains(file.name) != false

    /**
     * Notes what [file] holds unless Creator left it so, called right before Creator changes, moves, or deletes it: what
     * someone else wrote there may go on in what Creator writes ([foundSince]). Reads the file only then.
     */
    public fun noteFound(file: File) {
        val key = file.absoluteFile
        val stamp = FileStamp.of(file)
        if (stamp == FileStamp.MISSING || left[key] == stamp) return
        val hash = try {
            file.contentHash()
        } catch (_: IOException) {
            UNREADABLE
        }
        synchronized(this) { found.merge(key.path, mapOf(hash to recordCount.incrementAndGet())) { old, new -> old + new } }
    }

    /**
     * Notes that [file] holds again what it held before an assistant's turn the user undid, whoever changed it since: the
     * user's own if it [isUsers], or else [UNAPPROVED]. [ProjectWatcher] still reports it ([recordForWatcher]).
     */
    @Synchronized
    internal fun recordPutBack(file: File, isUsers: Boolean) {
        val key = file.absoluteFile
        left[key] = FileStamp.of(file)
        found.remove(key.path)
        val recorded = recordCount.incrementAndGet()
        recordForWatcher(key, recorded)
        if (!isUsers) lastOthersWrite.accumulateAndGet(recorded) { last, new -> maxOf(last, new) }
        writes[key.path] = mapOf((if (isUsers) USER else UNAPPROVED) to recorded)
    }

    /**
     * The files Creator changed since [checkpoint] that held something neither Creator nor anyone before [checkpoint]
     * wrote ([noteFound]), by their paths from [rootDirectory].
     */
    public fun foundSince(checkpoint: FileCheckpoint, rootDirectory: File): Set<String> {
        val root = rootDirectory.absoluteFile
        return found.mapNotNullTo(HashSet()) { (file, contents) ->
            val path = File(file).relativeTo(root).invariantSeparatorsPath
            path.takeIf { contents.any { (hash, generation) -> generation > checkpoint.ownWritesGeneration && hash != checkpoint.hashes[path] } }
        }
    }

    /**
     * Who wrote each file [record] and [editing] noted since [generation] was the newest, by its path from [rootDirectory]:
     * [CREATOR] for Creator's background work.
     */
    public fun writersSince(generation: Long, rootDirectory: File): Map<String, Set<String>> {
        val root = rootDirectory.absoluteFile
        return buildMap {
            writes.forEach { (file, byWriter) ->
                val writers = byWriter.filterValues { it > generation }.keys
                if (writers.isNotEmpty()) put(File(file).relativeTo(root).invariantSeparatorsPath, writers)
            }
        }
    }

    /**
     * Whether anyone but the user or Creator itself wrote a file since [generation] was the newest, even one that undoing a
     * turn put back since, which [writersSince] no longer tells.
     */
    public fun isWrittenByOthersSince(generation: Long): Boolean = lastOthersWrite.get() > generation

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
    public fun isAsLastWritten(file: File): Boolean = left[file.absoluteFile] == FileStamp.of(file)

    /**
     * How [record] or [recordForWatcher] last left each file it noted since [generation] was the newest, by the file as it was named then: where a
     * [File] ignores case, [records] goes on with the name it first had.
     */
    internal fun recordedSince(generation: Long): Map<File, Record> =
        if (this.generation == generation) emptyMap() else records.values.filter { it.generation > generation }.associateBy { it.file }

    /**
     * How [record] found [file], or a null [stamp] for one [recordForWatcher] noted, and the [OwnWrites.generation] that made.
     */
    internal class Record(val file: File, val stamp: FileStamp?, val generation: Long)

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
         * Who [writersSince] says wrote a file that undoing a turn put back to what an agent may have written before the turn.
         */
        public const val UNAPPROVED: String = "unapproved"

        /**
         * Stands for a content [noteFound] couldn't read, which is no file's hash.
         */
        private const val UNREADABLE = ""
    }
}
