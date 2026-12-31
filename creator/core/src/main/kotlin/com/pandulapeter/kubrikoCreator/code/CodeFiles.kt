/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.code

import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.project.FileStamp
import com.pandulapeter.kubrikoCreator.project.ProjectRoot
import com.pandulapeter.kubrikoCreator.project.withEachLineBreakOf
import com.pandulapeter.kubrikoCreator.project.withLineBreaksOf
import com.pandulapeter.kubrikoCreator.project.withUnixLineBreaks
import com.pandulapeter.kubrikoCreator.screenplay.utf8TextOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.IOException
import java.nio.file.LinkOption

/**
 * The project's text files, by their paths from [rootDirectory], for the code editor. Every call but [fileOf] and [follow]
 * blocks.
 */
public class CodeFiles(
    private val rootDirectory: File,
) {
    /**
     * The file at [path], or null for one outside the project.
     */
    public fun fileOf(path: String): File? {
        val root = rootDirectory.absoluteFile.normalize()
        return File(root, path).normalize().takeIf { it != root && it.startsWith(root) }
    }

    /**
     * Whether there is a file at [path] called exactly that, which on a disk that ignores capital letters one renamed to
     * another case of its name isn't any more.
     */
    public fun isAt(path: String): Boolean = try {
        fileOf(path)?.takeIf { it.isFile }?.let { it.toPath().toRealPath(LinkOption.NOFOLLOW_LINKS).fileName.toString() == it.name } == true
    } catch (_: IOException) {
        false
    }

    public fun read(path: String): CodeFile {
        val file = fileOf(path)?.takeIf { it.isFile } ?: return CodeFile.Gone
        return try {
            if (file.length() > MAXIMUM_BYTES) return CodeFile.TooLong
            val read = file.readBytes().utf8TextOrNull() ?: return CodeFile.NotText
            val text = read.withUnixLineBreaks()
            when {
                NO_TEXTS_CHARACTER in text -> CodeFile.NotText
                text.length > MAXIMUM_LENGTH -> CodeFile.TooLong
                else -> CodeFile.Text(text, hasWindowsLineBreaks = text.length != read.length)
            }
        } catch (_: IOException) {
            if (file.exists()) CodeFile.Unreadable else CodeFile.Gone
        }
    }

    /**
     * What is at [path] now and after every change to it, whoever makes it, read on [ioDispatcher] once its size or time
     * changed, looked at every [intervalInMilliseconds]. A text is told of each time it was written, even as it was last told, since
     * whoever follows it may have written another in between. One that couldn't be read is tried again. While the project's folder
     * is gone, which may come back, nothing is told.
     */
    public fun follow(path: String, ioDispatcher: CoroutineDispatcher, intervalInMilliseconds: Long = 500): Flow<CodeFile> = flow {
        var last: FileStamp? = null
        while (true) {
            val stamp = fileOf(path)?.let(FileStamp::of)
            if (stamp == null || (stamp != last && ProjectRoot.isPresent(rootDirectory))) {
                val file = read(path)
                last = stamp.takeIf { file != CodeFile.Unreadable }
                emit(file)
            }
            delay(intervalInMilliseconds)
        }
    }.distinctUntilChanged { old, new -> old == new && new !is CodeFile.Text }.flowOn(ioDispatcher)

    /**
     * What the file at [path] holds if its lines end in both kinds of line breaks, which [read] can't tell, or null.
     */
    public fun readMixingLineBreaks(path: String): String? = fileOf(path)?.takeIf { it.isFile }?.readText()?.takeIf { it != it.withLineBreaksOf(it) }

    /**
     * Writes the file at [path] with [text], keeping the line break each of its lines has, or creates it and the folders it
     * needs.
     *
     * @param hasWindowsLineBreaks Which line breaks it gets when it is created.
     * @param isExact Whether [text] is written with the line breaks it has, as putting back what the file held is.
     */
    @EditorMutation
    public fun write(path: String, text: String, hasWindowsLineBreaks: Boolean = false, isExact: Boolean = false) {
        ProjectRoot.requirePresent(rootDirectory)
        val file = fileOf(path) ?: throw IOException("$path isn't in the project.")
        file.parentFile.mkdirs()
        file.writeTextAtomically(
            when {
                isExact -> text
                file.isFile -> text.withEachLineBreakOf(file.readText())
                hasWindowsLineBreaks -> text.withLineBreaksOf("\r\n")
                else -> text
            },
        )
    }

    @EditorMutation
    public fun delete(path: String) {
        ProjectRoot.requirePresent(rootDirectory)
        val file = fileOf(path) ?: throw IOException("$path isn't in the project.")
        if (!file.delete() && file.exists()) throw IOException("${file.path} couldn't be deleted.")
    }

    public companion object {
        /**
         * How long a file the code editor shows can be, in characters: more than any written by hand, while a generated one
         * past it would only make typing slow.
         */
        public const val MAXIMUM_LENGTH: Int = 500_000

        /**
         * Whether [text] is one [read] would show again, so that nothing is saved that couldn't be edited any more.
         */
        public fun canHold(text: String): Boolean = text.length <= MAXIMUM_LENGTH && NO_TEXTS_CHARACTER !in text

        /**
         * How large a file is read at all: a character takes at most three bytes in UTF-8, or four for two of them, and one that
         * ends a line may have another before it.
         */
        private const val MAXIMUM_BYTES = MAXIMUM_LENGTH * 3L
        private const val NO_TEXTS_CHARACTER = '\u0000'
    }
}
