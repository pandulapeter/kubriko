/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Quits the app in order, once, however it was asked to: by the window's close button or by the system (the macOS Quit
 * menu, the Dock, logging out). Used on the main thread.
 *
 * @param leaving Runs what it is given once the open project may be left, or never when the user keeps it open.
 * @param shutdown Closes everything app-wide, bounded by its own timeout.
 * @param exit Ends the app, also after a [shutdown] that threw.
 */
internal class AppQuit(
    private val scope: CoroutineScope,
    private val leaving: (proceed: () -> Unit) -> Unit,
    private val shutdown: suspend () -> Unit,
    private val exit: () -> Unit,
) {
    private val _isQuitting = MutableStateFlow(false)

    /**
     * Whether the app is shutting down, from when the project may be left until the app exits.
     */
    val isQuitting = _isQuitting.asStateFlow()

    fun request() = leaving {
        if (_isQuitting.compareAndSet(expect = false, update = true)) {
            scope.launch {
                try {
                    shutdown()
                } finally {
                    exit()
                }
            }
        }
    }
}
