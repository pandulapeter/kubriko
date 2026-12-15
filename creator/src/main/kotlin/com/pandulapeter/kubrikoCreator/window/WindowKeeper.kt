/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.window

import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import com.pandulapeter.kubrikoCreator.settings.SavedWindow
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import java.awt.Rectangle

/**
 * Opens the window where it was [saved] ([initialWindow]), and hands where the user puts it to [save]. A place it was
 * opened in instead, as its screen is gone, isn't saved until the window is moved, so the screen's return brings it back.
 *
 * @param screens The part of each screen windows can use, the primary one first.
 */
internal class WindowKeeper(
    saved: SavedWindow?,
    screens: List<Rectangle>,
    private val save: (SavedWindow) -> Unit,
) {
    private var last = initialWindow(saved, screens)

    /**
     * The window's own state.
     */
    val state = WindowState(
        placement = if (last.isMaximized) WindowPlacement.Maximized else WindowPlacement.Floating,
        position = WindowPosition(last.x.dp, last.y.dp),
        size = DpSize(last.width.dp, last.height.dp),
    )

    /**
     * Saves each change once the window has rested for a moment, for as long as it is collected.
     */
    @OptIn(FlowPreview::class)
    suspend fun saveChanges() = snapshotFlow { listOf(state.placement, state.position, state.size) }
        .debounce(RESTING_TIME_IN_MILLISECONDS)
        .collect { saveNow() }

    /**
     * Saves where the window is now, if it changed. A minimized window's place isn't one.
     */
    fun saveNow() {
        if (state.isMinimized) return
        val window = savedWindowOf(previous = last, placement = state.placement, position = state.position, size = state.size)
        if (window != last) {
            last = window
            save(window)
        }
    }

    private companion object {
        const val RESTING_TIME_IN_MILLISECONDS = 500L
    }
}
