/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.git

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.git.ChangeEntry
import com.pandulapeter.kubrikoCreator.ui.LocalPlaceOpening
import com.pandulapeter.kubrikoCreator.ui.components.LocalSystemOpening
import java.io.File

/**
 * Opens what changed in the project in [rootDirectory] in the editor, or, when that has no view of it, in the system's app
 * for its first file.
 */
@Composable
internal fun rememberChangeOpening(rootDirectory: File): (ChangeEntry) -> Unit {
    val places = LocalPlaceOpening.current
    val system = LocalSystemOpening.current
    return remember(rootDirectory, places, system) {
        { entry ->
            val isShown = if (entry.isBlockType) places.open(CommandTarget.BlockType(entry.title)) else entry.paths.any(places::openPath)
            if (!isShown) entry.paths.firstOrNull()?.let { system.openFile(File(rootDirectory, it)) }
        }
    }
}
