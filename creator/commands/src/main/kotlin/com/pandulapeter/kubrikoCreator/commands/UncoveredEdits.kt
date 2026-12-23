/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.project.FileCheckpoints
import java.io.File

/**
 * What agents said they edit that no checkpoint holds ([FileCheckpoints.covers]), so comparing files never shows it: a
 * library's code in `node_modules`, a startup script of Gradle's in the user's home folder. Markdown isn't code, and is
 * where agents keep plans and notes of their own outside the project.
 */
internal class UncoveredEdits(
    private val rootDirectory: File,
    private val checkpoints: FileCheckpoints,
) {
    /**
     * The number of the last edit of each file, by the path the agent gave.
     */
    private val edits = HashMap<String, Long>()
    private var count = 0L

    /**
     * How many edits were noted so far, which tells later ones apart ([since]).
     */
    val latest: Long
        @Synchronized get() = count

    /**
     * Notes that an agent edits the files at [paths].
     */
    @Synchronized
    fun note(paths: Collection<String>) = paths.forEach { edits[it] = ++count }

    /**
     * The files edited after the first [edit] ones that no checkpoint holds, from the project's root where they are in it.
     * Blocks.
     */
    fun since(edit: Long): List<String> {
        val later = synchronized(this) { edits.filterValues { it > edit }.keys.toList() }
        return later.filter { !it.endsWith(".md", ignoreCase = true) && !checkpoints.covers(it) }.map(::shownPathOf).distinct().sorted()
    }

    /**
     * Forgets the first [edit] ones, which the user allowed to run.
     */
    @Synchronized
    fun forgetUntil(edit: Long) {
        edits.values.removeAll { it <= edit }
    }

    private fun shownPathOf(path: String): String {
        val root = rootDirectory.absoluteFile
        return File(path).let { if (it.startsWith(root)) it.relativeTo(root) else it }.invariantSeparatorsPath
    }
}
