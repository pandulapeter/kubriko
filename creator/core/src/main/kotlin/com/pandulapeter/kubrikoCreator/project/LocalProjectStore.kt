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

import com.pandulapeter.kubrikoCreator.foundation.JsonFileStore
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import kotlinx.serialization.KSerializer
import java.io.File
import java.io.IOException

/**
 * One value Kubriko Creator keeps of a project for this computer alone, in a file of `.kubriko/local/` ([FOLDER]). The folder
 * ignores itself in git, since a project Creator didn't make doesn't ignore it. Every call blocks.
 */
public class LocalProjectStore<T>(
    private val rootDirectory: File,
    fileName: String,
    serializer: KSerializer<T>,
) {
    private val store = JsonFileStore(File(File(rootDirectory, FOLDER), fileName), serializer)

    public fun read(): T? = when (val read = store.read()) {
        is JsonFileStore.Read.Found -> read.value
        else -> null
    }

    /**
     * Writes [value], returning false when the file was left as it was, as it is while the project's folder is gone.
     */
    public fun write(value: T): Boolean {
        if (!ProjectRoot.isPresent(rootDirectory)) return false
        prepareFolder(rootDirectory)
        return store.write(value)
    }

    public companion object {
        public const val FOLDER: String = ".kubriko/local"

        /**
         * Creates the [FOLDER] of the project in [rootDirectory], ignoring itself in git, and returns it.
         */
        internal fun prepareFolder(rootDirectory: File): File {
            val folder = File(rootDirectory, FOLDER)
            val gitignore = File(folder, ".gitignore")
            if (gitignore.exists()) return folder
            try {
                folder.mkdirs()
                gitignore.writeTextAtomically("*\n")
            } catch (_: IOException) {
                // What goes in the folder is still worth keeping; git then only lists the folder as new.
            }
            return folder
        }
    }
}
