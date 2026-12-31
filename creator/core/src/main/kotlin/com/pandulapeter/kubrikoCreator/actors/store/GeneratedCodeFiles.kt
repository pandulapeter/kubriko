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

import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.codegen.GeneratedFile
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.project.withLineBreaksOf
import java.io.File

/**
 * The generated files in [directory] that [BlockTypeStore] writes, with what it knows of each, so that it never writes
 * over one changed by hand and doesn't read again one that didn't change.
 *
 * @param record Notes each file it writes or deletes as Creator's own ([com.pandulapeter.kubrikoCreator.project.OwnWrites]).
 */
internal class GeneratedCodeFiles(
    private val rootDirectory: File,
    private val directory: File,
    private val location: GeneratedCodeLocation,
    private val record: (File) -> Unit = {},
) {
    /**
     * What each generated file held when Kubriko Creator last read or wrote it, by type name, with the length and
     * modification time it had then, so that a file whose new code is the same isn't read again unless it changed since.
     */
    private val generatedTexts = HashMap<String, KnownFile>()

    private class KnownFile(val text: String, val length: Long, val lastModified: Long)

    /**
     * The types whose generated code was changed by hand, as last found: one whose code didn't change since stays here.
     * Each has the length and modification time its file had then, so that one changed again is read again.
     */
    private val _changedByHand = HashMap<String, FileStamp>()
    val changedByHand: Set<String> get() = _changedByHand.keys

    private data class FileStamp(val length: Long, val lastModified: Long)

    private val File.stamp get() = FileStamp(length(), lastModified())

    /**
     * The generated files the last [removeLeftovers] kept because they were changed by hand, by path from the project root.
     */
    var leftoversChangedByHand = emptySet<String>()
        private set

    /**
     * The generated files not being generated that a regeneration left there on purpose, by name, as they were then: those
     * changed by hand, those code changed by hand names, and those named like another in other capital letters.
     */
    private val kept = HashMap<String, FileStamp>()

    fun fileOf(name: String) = File(rootDirectory, location.generatedPathOf(name))

    /**
     * Forgets what is known of the generated file [name].
     */
    fun forget(name: String) {
        generatedTexts.remove(name)
        _changedByHand.remove(name)
    }

    /**
     * Whether the generated file [name] was changed by hand, so that it stays as it is, and has no [text] in it.
     */
    fun isKeptWithout(name: String, text: String): Boolean {
        val file = fileOf(name)
        generatedTexts[name]?.let { known -> if (known.length == file.length() && known.lastModified == file.lastModified()) return false }
        return file.isFile && file.readText().let { text !in it && !GeneratedFile.isUnchanged(it) }
    }

    /**
     * Deletes the generated files that belong to none of [typeNames] and aren't one of the files every project has,
     * unless they were changed by hand, and returns their paths from the project root. Names are compared ignoring case,
     * since on most file systems a file differing only in case is the type's own.
     */
    fun removeLeftovers(typeNames: Set<String>): List<String> {
        val currentNames = (typeNames + GeneratedNames.ALL).mapTo(HashSet()) { it.lowercase() }
        val removed = ArrayList<String>()
        val keptChangedByHand = HashSet<String>()
        val (belonging, leftovers) = generatedFiles().partition { it.nameWithoutExtension.lowercase() in currentNames }
        belonging.filter { it.nameWithoutExtension !in typeNames && it.nameWithoutExtension !in GeneratedNames.ALL }.forEach(::keep)
        leftovers.forEach { file ->
            val path = file.relativeTo(rootDirectory).invariantSeparatorsPath
            when {
                !GeneratedFile.isUnchanged(file.readText()) -> {
                    keep(file)
                    keptChangedByHand += path
                }
                file.delete() -> {
                    record(file)
                    removed += path
                }
            }
        }
        (generatedTexts.keys + _changedByHand.keys).filter { it !in typeNames && it !in GeneratedNames.ALL }.forEach(::forget)
        kept.entries.removeAll { (name, stamp) -> fileOf(name).stamp != stamp }
        leftoversChangedByHand = keptChangedByHand
        return removed.sorted()
    }

    private fun keep(file: File) {
        kept[file.nameWithoutExtension] = file.stamp
    }

    private fun generatedFiles() = directory.listFiles().orEmpty().filter { it.isFile && it.extension == "kt" }

    /**
     * Whether every generated file this store knows, those changed by hand and those [kept] included, is still as it last
     * found it.
     */
    fun areAsLeft() = generatedTexts.all { (name, known) ->
        val file = fileOf(name)
        known.length == file.length() && known.lastModified == file.lastModified()
    } && (_changedByHand.entries + kept.entries).all { (name, stamp) -> fileOf(name).stamp == stamp }

    /**
     * Whether there is a generated file this store neither wrote nor [kept] as it is, such as that of a deleted type someone
     * put back. Reads no file, so one that can't be read is no problem.
     */
    fun hasUnknown() = generatedFiles().any { file ->
        file.nameWithoutExtension.let { it !in generatedTexts && it !in _changedByHand && kept[it] != file.stamp }
    }

    /**
     * Writes the generated file [name], or deletes it if [text] is null, unless it was changed by hand (and isn't being
     * [isOverwriting]). A file that already holds [text] is left alone, without even reading it when this store wrote
     * or read that text last. A file isn't deleted while code changed by hand names it, which would no longer compile.
     * [text] is as it is generated for a project with the template's packages, and is written for this one's.
     */
    fun writeUnlessChangedByHand(name: String, text: String?, isOverwriting: Boolean = false) =
        writeAsIs(name, text?.let { GeneratedFile.withResourcesFrom(it, location) }, isOverwriting)

    private fun writeAsIs(name: String, text: String?, isOverwriting: Boolean) {
        val file = fileOf(name)
        val known = generatedTexts[name]
        if (!isOverwriting && known != null && known.text == text && known.length == file.length() && known.lastModified == file.lastModified()) return
        val current = if (file.isFile) file.readText() else null
        if (current != null && !isOverwriting && !GeneratedFile.isUnchanged(current)) {
            _changedByHand[name] = file.stamp
            generatedTexts.remove(name)
            return
        }
        _changedByHand.remove(name)
        if (text == null) {
            if (current != null && isNamedInCodeChangedByHand(name)) {
                keep(file)
                generatedTexts.remove(name)
                return
            }
            if (file.delete()) record(file)
            generatedTexts.remove(name)
        } else {
            if (current?.replace("\r\n", "\n") != text) {
                file.parentFile.mkdirs()
                file.writeTextAtomically(current?.let(text::withLineBreaksOf) ?: text)
                record(file)
            }
            generatedTexts[name] = KnownFile(text, file.length(), file.lastModified())
        }
    }

    private fun isNamedInCodeChangedByHand(name: String) = generatedFiles().any { file ->
        file.nameWithoutExtension != name && file.readText().let { name in it && !GeneratedFile.isUnchanged(it) }
    }
}
