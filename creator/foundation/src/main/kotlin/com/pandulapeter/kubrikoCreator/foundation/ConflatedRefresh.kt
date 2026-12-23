/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.foundation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * Runs [refresh] for each [request], one at a time on the dispatcher of [scope], so an older result never replaces a newer
 * one. The requests made during a run are answered by one more run after it, which sees what they were made about.
 * What [refresh] throws is reported ([reportProblem]), and the next request runs it again.
 */
public class ConflatedRefresh(
    scope: CoroutineScope,
    private val refresh: suspend () -> Unit,
) {
    private val requests = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            for (request in requests) {
                // A request made before the scope was cancelled is received without a check, so no run starts after it.
                ensureActive()
                try {
                    refresh()
                } catch (exception: Exception) {
                    ensureActive()
                    reportProblem(exception)
                }
            }
        }
    }

    /**
     * Has [refresh] run once more, without waiting for it.
     */
    public fun request() {
        requests.trySend(Unit)
    }
}
