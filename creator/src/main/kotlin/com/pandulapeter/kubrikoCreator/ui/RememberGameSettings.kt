/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalWindowInfo
import com.pandulapeter.kubrikoCreator.commands.CommandHistory
import com.pandulapeter.kubrikoCreator.project.GameSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * How the project's game starts and runs, or null while that isn't known: not read yet, or a build that doesn't read
 * them.
 */
internal val LocalGameSettings = compositionLocalOf<GameSettings?> { null }

/**
 * The game settings of the project in [rootDirectory], read again after every change made here, every time the
 * project's files changed outside Kubriko Creator ([outsideChanges]), and when the user comes back to the window, having
 * maybe changed them in another program a moment ago.
 */
@Composable
internal fun rememberGameSettings(rootDirectory: File, history: StateFlow<CommandHistory>, outsideChanges: StateFlow<Int>): GameSettings? {
    val currentHistory by history.collectAsState()
    val currentOutsideChanges by outsideChanges.collectAsState()
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused
    return produceState<GameSettings?>(null, rootDirectory, currentHistory, currentOutsideChanges, isWindowFocused) {
        value = withContext(Dispatchers.IO) {
            try {
                GameSettings.read(rootDirectory)?.settings
            } catch (_: IOException) {
                null
            }
        }
    }.value
}
