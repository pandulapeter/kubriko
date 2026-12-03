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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

/**
 * The files Kubriko Creator itself wrote or deleted in a project, as they were right after, so that [ProjectWatcher]
 * doesn't take Creator's own changes for someone else's and reload what Creator already has in memory. A file changed
 * again since counts as changed elsewhere.
 */
public class OwnWrites {
    private val stamps = ConcurrentHashMap<File, FileStamp>()
    private val generations = ConcurrentHashMap<File, Long>()
    private val recordCount = AtomicLong()
    private val listeners = CopyOnWriteArrayList<(File) -> Unit>()

    /**
     * Raised by every [record], so that a [ProjectSnapshot] taken before one of Creator's own writes can be told apart.
     */
    public val generation: Long get() = recordCount.get()

    /**
     * Notes that Creator just wrote or deleted [file].
     */
    public fun record(file: File) {
        stamps[file.absoluteFile] = FileStamp.of(file)
        generations[file.absoluteFile] = recordCount.incrementAndGet()
        listeners.forEach { it(file.absoluteFile) }
    }

    /**
     * The files [record] noted since [generation] was the newest.
     */
    public fun writtenSince(generation: Long): Set<File> = generations.filterValues { it > generation }.keys

    /**
     * Calls [listener] with every file [record] notes from now on, on the thread that wrote it: how what reads files
     * Creator writes through more than one store hears of all of them, since the watcher doesn't report Creator's own.
     */
    public fun addListener(listener: (File) -> Unit) {
        listeners += listener
    }

    /**
     * Whether [file] is as Creator left it, judging by [stamp], its state now.
     */
    internal fun isOwn(file: File, stamp: FileStamp) = stamps[file.absoluteFile] == stamp
}
