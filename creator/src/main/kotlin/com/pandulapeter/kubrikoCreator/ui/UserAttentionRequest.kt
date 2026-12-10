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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalWindowInfo
import java.awt.Taskbar

/**
 * Asks the system for the user's attention once [isNeeded] turns true while the window isn't focused, so a user in
 * another app learns that the assistant waits for them.
 */
@Composable
internal fun UserAttentionRequest(
    isNeeded: Boolean,
    request: () -> Unit = ::requestUserAttention,
) {
    val isWindowFocused by rememberUpdatedState(LocalWindowInfo.current.isWindowFocused)
    val currentRequest by rememberUpdatedState(request)
    LaunchedEffect(isNeeded) {
        if (isNeeded && !isWindowFocused) currentRequest()
    }
}

/**
 * Bounces the Dock icon once on macOS and flashes the taskbar button on Windows, where the system supports it.
 */
private fun requestUserAttention() {
    try {
        if (!Taskbar.isTaskbarSupported()) return
        val taskbar = Taskbar.getTaskbar()
        if (taskbar.isSupported(Taskbar.Feature.USER_ATTENTION)) taskbar.requestUserAttention(true, false)
    } catch (_: UnsupportedOperationException) {
    } catch (_: SecurityException) {
    }
}
