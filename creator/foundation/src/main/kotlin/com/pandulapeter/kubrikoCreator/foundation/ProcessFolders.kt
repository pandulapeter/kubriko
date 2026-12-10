/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.foundation

import java.io.File
import java.nio.file.Files

/**
 * Folders for what lasts only as long as the Kubriko Creator that made it, each named after its process, so that the
 * ones a Kubriko Creator that crashed or was killed left behind are told from those in use, and deleted.
 */
public object ProcessFolders {

    /**
     * Creates a folder of this process in [parent], its name starting with [prefix], after deleting those that
     * processes that ended left there ([deleteLeftBehind]).
     */
    public fun create(parent: File, prefix: String): File {
        deleteLeftBehind(parent, prefix)
        return Files.createTempDirectory(parent.apply { mkdirs() }.toPath(), "$prefix-${ProcessHandle.current().pid()}-").toFile()
    }

    /**
     * Deletes the folders in [parent] whose names start with [prefix], except those of processes that still run.
     */
    public fun deleteLeftBehind(parent: File, prefix: String) {
        parent.listFiles { file -> file.isDirectory && file.name.startsWith(prefix) }?.forEach { folder ->
            val owner = folder.name.removePrefix("$prefix-").substringBefore('-').toLongOrNull()
            if (owner == null || !ProcessHandle.of(owner).isPresent) folder.deleteRecursively()
        }
    }
}
