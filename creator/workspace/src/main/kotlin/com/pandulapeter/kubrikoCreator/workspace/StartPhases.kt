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

/**
 * Says what a starting game waits for in the [console] and to [onPhase] at once, so the two never tell different things.
 */
internal class StartPhases(
    private val console: ConsoleLog,
    private val onPhase: (StartPhase?) -> Unit,
) {
    fun begin(status: WorkspaceStatus, vararg arguments: String) {
        val phase = StartPhase(status, arguments.toList())
        console.append(ConsoleEntry.Status(phase.status, arguments = phase.arguments))
        onPhase(phase)
    }

    /**
     * Notes that only the build is waited for again.
     */
    fun end() = onPhase(null)
}
