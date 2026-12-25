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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import com.pandulapeter.kubrikoCreator.project.withUnixLineBreaks
import java.io.File
import java.io.IOException

/**
 * What a Kubriko Creator that ended between writing the file of a definition moved to another folder and deleting the one it
 * was in left (as when another program holds that one on Windows): two files of one name holding the same, neither of which
 * would be loaded, since nothing says which one is meant.
 */
internal object InterruptedMoves {

    /**
     * Deletes every such file in [rootDirectory] but the one written last, noting it through [record]. Files that differ, or
     * can't be read or deleted, stay. Blocks.
     */
    fun finish(rootDirectory: File, record: (File) -> Unit) {
        (BlockTypeKind.entries.map { it.directory } + DefinitionKinds.all.filter { it.hasFolders }.map { it.directory }).forEach { directory ->
            filesIn(File(rootDirectory, directory)).groupBy { it.name }.values.filter { it.size > 1 }.forEach { files -> keepLast(files, record) }
        }
    }

    private fun filesIn(folder: File) = try {
        ProjectTree.walkListable(folder).filter { it.isFile && it.extension == "json" }.toList()
    } catch (_: IOException) {
        emptyList()
    }

    private fun keepLast(files: List<File>, record: (File) -> Unit) {
        val texts = try {
            files.mapTo(HashSet()) { it.readText().withUnixLineBreaks() }
        } catch (_: IOException) {
            return
        }
        if (texts.size > 1) return
        val last = files.sortedBy { it.path }.maxBy { it.lastModified() }
        files.filter { it != last && it.delete() }.forEach(record)
    }
}
