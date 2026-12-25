/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.code

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import com.pandulapeter.kubrikoCreator.code.CodeFiles
import com.pandulapeter.kubrikoCreator.screenplay.MovedFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Has each of the [tabs] go on with its file where Kubriko Creator moved it, or moved it back ([movedFiles]), telling
 * [onMoved], unless another file is where it was by now. One moved while no file was shown is followed once one is.
 */
@Composable
internal fun FollowingMovedFiles(
    tabs: CodeTabs,
    files: CodeFiles,
    movedFiles: MovedFiles,
    onMoved: (from: String, to: String) -> Unit,
) {
    val revision by movedFiles.revision.collectAsState()
    val currentOnMoved by rememberUpdatedState(onMoved)
    val paths = tabs.paths.toList()
    LaunchedEffect(revision, paths) {
        paths.forEach { path ->
            val newPath = movedFiles.whereIs(path) ?: return@forEach
            val isMoved = withContext(Dispatchers.IO) { !files.isAt(path) && files.isAt(newPath) }
            if (isMoved) {
                tabs.move(path, newPath)
                currentOnMoved(path, newPath)
            }
        }
    }
}
