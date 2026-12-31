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

import com.pandulapeter.kubrikoCreator.project.FileCheckpoint
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import java.io.File

/**
 * The files that changed between [from] and [now] that weren't Creator's alone, written for the user: changed by an
 * agent's own tools, by a command of an agent, or since by someone else, or holding what one of them wrote before
 * Creator changed it for the user. A file created and gone since counts too while the user's changes are left, since
 * a rename carries what it held into one of theirs. Screenplay pages aren't code. Reads the disk.
 */
internal fun CommandContext.agentChangesBetween(from: FileCheckpoint, now: FileCheckpoint): List<String> {
    val root = project.rootDirectory.absoluteFile
    val ownWrites = scenes.ownWrites
    val writers = ownWrites.writersSince(from.ownWritesGeneration, root)
    val found = ownWrites.foundSince(from, root)
    fun isAgents(path: String) = path in found || writers[path].orEmpty().any { it != OwnWrites.USER && it != OwnWrites.CREATOR }

    // A path that is gone while a file is there is the old name of one renamed only in capitals, which is told of by its new one.
    fun isAsLastWritten(path: String) = File(root, path).let { file -> ownWrites.isAsLastWritten(file) || (path !in now && file.exists()) }
    fun isTakenOver(path: String) = path !in from && path !in now && OwnWrites.USER in writers[path].orEmpty() && isAgents(path)
    val (agents, users) = from.changesUntil(now).filter { PageNaming.nameOf(it) == null }
        .partition { path -> path !in writers || isAgents(path) || !isAsLastWritten(path) }
    val takenOver = if (users.any { OwnWrites.USER in writers.getValue(it) }) writers.keys.filter { PageNaming.nameOf(it) == null && isTakenOver(it) } else emptyList()
    return agents + takenOver
}
