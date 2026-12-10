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

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * What is asked before the open project is left (closed, replaced by another, or by quitting): first whether to stop
 * the assistant's turn, while one runs, and only then the project's own guard (the sprite editor's unsaved changes),
 * whose Discard drops the draft at once, while keeping the assistant working loses nothing. The turns are stopped only
 * once both let the user leave. Used on the main thread.
 *
 * @param isAssistantWorking Whether a turn runs in any of the assistant's conversations.
 * @param stopAssistant Asks every running turn to stop.
 */
internal class LeavingGuard(
    private val isAssistantWorking: () -> Boolean,
    private val stopAssistant: () -> Unit,
) {
    private var pending: PendingLeave? = null
    private val _isAsking = MutableStateFlow(false)

    /**
     * Whether the user is being asked whether to stop the assistant's turn, until [confirm] or [dismiss].
     */
    val isAsking: StateFlow<Boolean> = _isAsking.asStateFlow()

    /**
     * Runs [proceed] once the open project may be left: at once, after the user confirmed stopping the assistant's turn,
     * or never when they keep the project open. A second call while the first asks replaces it.
     *
     * @param projectGuard The open project's own guard, which calls what it is given once its changes are saved or
     *   discarded, or null when no project is open, which leaves at once.
     */
    fun leave(projectGuard: ((proceed: () -> Unit) -> Unit)?, proceed: () -> Unit) {
        if (projectGuard == null) {
            proceed()
            return
        }
        val leave = PendingLeave(projectGuard, proceed)
        if (isAssistantWorking()) {
            pending = leave
            _isAsking.value = true
        } else {
            leave.afterTheAssistant()
        }
    }

    /**
     * Stops the assistant's turn and leaves, once the project's own guard lets the user go.
     */
    fun confirm() {
        val leave = pending ?: return
        dismiss()
        leave.afterTheAssistant()
    }

    /**
     * Keeps the project open and the assistant working.
     */
    fun dismiss() {
        pending = null
        _isAsking.value = false
    }

    private fun PendingLeave.afterTheAssistant() = projectGuard {
        stopAssistant()
        proceed()
    }

    private class PendingLeave(
        val projectGuard: (proceed: () -> Unit) -> Unit,
        val proceed: () -> Unit,
    )
}
