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
 * menu, the Dock, logging out). A system that asked gets its answer only once the app has shut down, so a logout goes on after it, or at once
 * a refusal when leaving the project has to ask, since nothing tells when the user decided to stay. Used on the main thread.
 *
 * @param leaving Runs what it is given once the open project may be left, or never when the user keeps it open.
 * @param shutdown Closes everything app-wide, bounded by its own timeout.
 * @param exit Ends the app, also after a [shutdown] that threw, unless the system waits for an answer, which ends it then.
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

    private var heldAnswer: SystemQuitAnswer? = null

    /**
     * Quits once the open project may be left.
     *
     * @param answer What the system that asked waits for, null when it was the user. While one is held, another request
     *   brings the same one again, so it is ignored.
     */
    fun request(answer: SystemQuitAnswer? = null) {
        if (_isQuitting.value) {
            heldAnswer = heldAnswer ?: answer
            return
        }
        var isDecided = false
        try {
            leaving {
                if (!_isQuitting.value) {
                    if (!isDecided) heldAnswer = answer
                    isDecided = true
                    quit()
                }
            }
        } finally {
            if (!isDecided) {
                isDecided = true
                answer?.cancel()
            }
        }
    }

    private fun quit() {
        _isQuitting.value = true
        scope.launch {
            try {
                shutdown()
            } finally {
                heldAnswer?.proceed() ?: exit()
            }
        }
    }
}
