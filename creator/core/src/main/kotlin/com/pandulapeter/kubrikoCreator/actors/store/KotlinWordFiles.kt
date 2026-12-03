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

import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.project.FileStamp
import com.pandulapeter.kubrikoCreator.project.ProjectTree
import java.io.File
import java.io.IOException

/**
 * The words of a project ([KotlinWordReader]) in [sourceDirectory], the folder its generated code can call functions of,
 * reading again only the files that changed since they were last read.
 */
internal class KotlinWordFiles(private val rootDirectory: File, private val sourceDirectory: File) {
    private val wordsByFile = HashMap<File, Pair<FileStamp, List<KotlinWord>>>()

    /**
     * The words, sorted by name; those of a file that can't be read now are the ones last read from it. Of several functions of one name, which a call couldn't tell apart, only the first is one.
     */
    @Synchronized
    fun read(): List<KotlinWord> {
        val files = ProjectTree.walkWithinSources(sourceDirectory).filter { it.isFile && it.extension == "kt" }.toSet()
        wordsByFile.keys.retainAll(files)
        return files.sorted().flatMap { file ->
            val stamp = FileStamp.of(file)
            val known = wordsByFile[file]
            if (known?.first == stamp) return@flatMap known.second
            try {
                KotlinWordReader.read(file.readText(), file.relativeTo(rootDirectory).invariantSeparatorsPath).also { wordsByFile[file] = stamp to it }
            } catch (_: IOException) {
                known?.second.orEmpty()
            }
        }.distinctBy { it.qualifiedName }.sortedBy { it.qualifiedName }
    }
}
