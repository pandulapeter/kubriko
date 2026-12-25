/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import java.io.File
import java.io.IOException

/**
 * [paths], as an agent wrote them (absolute, or from the project's root), as paths from the project's root, without those
 * outside it. Blocks.
 */
internal fun CommandContext.projectPathsOf(paths: Collection<String>): List<String> {
    if (paths.isEmpty()) return emptyList()
    val root = project.rootDirectory.canonicalFile
    return paths.mapNotNull { path ->
        try {
            File(path).let { if (it.isAbsolute) it else File(root, path) }.canonicalFile.takeIf { it.startsWith(root) }?.relativeTo(root)?.invariantSeparatorsPath
        } catch (_: IOException) {
            null
        }
    }
}
