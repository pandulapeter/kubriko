/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime

import com.pandulapeter.kubrikoCreator.project.FileStamp
import java.io.File

/**
 * The class files of the project's folders as the last load found them, so that the next one reads only those a build
 * wrote since: those with another length or modification time. One written again with the same length within the same
 * millisecond would be missed, which two builds never are.
 *
 * It keeps the size of the project's class output in memory, never more than the last load's, so it belongs to the
 * loader of one workspace and goes with it.
 */
internal class ClassFileCache(private val read: (File) -> ByteArray = File::readBytes) {
    private var files: Map<File, CachedFile> = emptyMap()

    private class CachedFile(val stamp: FileStamp, val bytes: ByteArray)

    /**
     * The bytes of every class file under [folders] by class name, the first folder's where two have the same class. The
     * map is the caller's to change; the bytes are shared with later loads.
     */
    @Synchronized
    fun classFilesOf(folders: List<File>): MutableMap<String, ByteArray> {
        val found = HashMap<File, CachedFile>()
        val classFiles = HashMap<String, ByteArray>()
        for (folder in folders) {
            folder.walkTopDown().filter { it.isFile && it.extension == "class" }.forEach { file ->
                // Taken before reading, so that a file written meanwhile is read again by the next load.
                val stamp = FileStamp(length = file.length(), lastModified = file.lastModified())
                val cached = files[file]?.takeIf { it.stamp == stamp } ?: CachedFile(stamp, read(file))
                found[file] = cached
                classFiles.putIfAbsent(file.relativeTo(folder).invariantSeparatorsPath.removeSuffix(".class").replace('/', '.'), cached.bytes)
            }
        }
        files = found
        return classFiles
    }
}
