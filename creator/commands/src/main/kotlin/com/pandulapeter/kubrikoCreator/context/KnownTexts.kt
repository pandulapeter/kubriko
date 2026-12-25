/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.project.FileStamp
import java.io.File

/**
 * The texts of files of the project in [rootDirectory], none of which is read again while its size and time are as when it last
 * was, but for one that couldn't be, since whatever looks through all of them does so at every pause in editing.
 *
 * @param readText Reads the file at a path from the project's root, or returns null if it can't.
 */
internal class KnownTexts(
    private val rootDirectory: File,
    private val readText: (path: String) -> String?,
) {
    private class ReadFile(val stamp: FileStamp, val isSettled: Boolean, val text: String?)

    private var lastRead = emptyMap<String, ReadFile>()

    /**
     * The text of each file at [paths], from the project's root, by its path, leaving out one that can't be read, and forgetting
     * all others.
     */
    @Synchronized
    fun read(paths: Collection<String>): Map<String, String> {
        val now = System.currentTimeMillis()
        lastRead = paths.associateWith { path ->
            val stamp = FileStamp.of(File(rootDirectory, path))
            lastRead[path]?.takeIf { it.text != null && it.isSettled && it.stamp == stamp } ?: ReadFile(stamp, isSettled = now - stamp.lastModified > SETTLING_MILLISECONDS, readText(path))
        }
        return buildMap { lastRead.forEach { (path, file) -> file.text?.let { put(path, it) } } }
    }

    private companion object {
        /**
         * How long after a file was last changed its time still can't tell a second change of the same length apart.
         */
        const val SETTLING_MILLISECONDS = 2_000L
    }
}
