/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The change the game playing now isn't updated with yet, since code an agent changed waits for the user to allow
 * running it. One game plays at a time, so its player ([GameReloader] or [WebPlayer]) is the only one asking.
 *
 * @param mayLoadChangedCode Whether the project's code as it is now may run without the user allowing it ([RunGate]).
 */
internal class HeldGameChange(
    private val console: ConsoleLog,
    private val mayLoadChangedCode: () -> Boolean = { true },
) {
    private val _isWaiting = MutableStateFlow(false)

    /**
     * Whether a change is held, which [applyApproved] applies.
     */
    val isWaiting: StateFlow<Boolean> = _isWaiting.asStateFlow()
    private var isApproved = false
    private var apply: () -> Unit = {}

    /**
     * Whether the game may be updated with the project's code as it is now. If not, the change is held until it may, when
     * [retry] is called, and the console says so with [waitingStatus], once however many changes follow.
     */
    fun mayApply(waitingStatus: WorkspaceStatus, retry: () -> Unit): Boolean {
        val mayApply = isApproved || mayLoadChangedCode()
        isApproved = false
        if (!mayApply && !_isWaiting.value) {
            apply = retry
            console.append(ConsoleEntry.Status(waitingStatus))
        }
        _isWaiting.value = !mayApply
        return mayApply
    }

    /**
     * Applies the change held, if any, which the user allowed to run, or which may run now.
     */
    fun applyApproved() {
        if (!_isWaiting.value) return
        isApproved = true
        apply()
    }

    /**
     * Forgets the change held, as the game it was for ended.
     */
    fun clear() {
        _isWaiting.value = false
        isApproved = false
        apply = {}
    }
}
