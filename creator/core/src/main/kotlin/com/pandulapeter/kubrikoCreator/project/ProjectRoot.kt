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

import java.io.File

/**
 * The project's folder, which every write requires: a write creates the folders it needs, so one made after the folder
 * was deleted or moved away would build a project at the old path holding only that change.
 */
public object ProjectRoot {
    public fun isPresent(rootDirectory: File): Boolean = rootDirectory.isDirectory

    /**
     * @throws ProjectFolderGoneException If [rootDirectory] is no longer a folder.
     */
    public fun requirePresent(rootDirectory: File) {
        if (!isPresent(rootDirectory)) throw ProjectFolderGoneException(rootDirectory)
    }
}
