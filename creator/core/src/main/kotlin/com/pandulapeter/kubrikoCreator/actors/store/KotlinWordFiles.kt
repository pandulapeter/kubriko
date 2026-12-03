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
 * reading again only the files that changed since they were last read. Its generated classes are in
 * [generatedPackage].
 */
internal class KotlinWordFiles(private val rootDirectory: File, private val sourceDirectory: File, private val generatedPackage: String) {
    private val knownFiles = HashMap<File, KnownFile>()

    /**
     * The words, sorted by name; those of a file that can't be read now are the ones last read from it. Of several functions of
     * one name, which a call couldn't tell apart, only the first is one.
     */
    @Synchronized
    fun read(): List<KotlinWord> {
        val files = ProjectTree.walkWithinSources(sourceDirectory).filter { it.isFile && it.extension == "kt" }.toSet()
        knownFiles.keys.retainAll(files)
        files.forEach { file ->
            val stamp = FileStamp.of(file)
            if (knownFiles[file]?.stamp != stamp) {
                try {
                    knownFiles[file] = KnownFile(stamp, file.readText(), file.relativeTo(rootDirectory).invariantSeparatorsPath)
                } catch (_: IOException) {
                    // What was last read from it stays.
                }
            }
        }
        val known = files.sorted().mapNotNull(knownFiles::get)
        val enums = known.flatMap { it.enums }
        return known.flatMap { it.wordsWith(enums, generatedPackage) }.distinctBy { it.qualifiedName }.sortedBy { it.qualifiedName }
    }

    /**
     * What a file said when its [stamp] was taken, whose text is kept only if it declares words, since the enums their
     * parameters take are in any file.
     */
    private class KnownFile(val stamp: FileStamp?, text: String, private val path: String) {
        val enums = KotlinEnum.allIn(text)
        private val text = text.takeIf(KotlinWordReader::mayHaveWords)
        private var words: Pair<List<KotlinEnum>, List<KotlinWord>>? = null

        fun wordsWith(enums: List<KotlinEnum>, generatedPackage: String): List<KotlinWord> {
            val text = text ?: return emptyList()
            words?.takeIf { it.first == enums }?.let { return it.second }
            return KotlinWordReader.read(text, path, enums, generatedPackage).also { words = enums to it }
        }
    }
}
