/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * When [BlockTypesController] reads the files again ([read]) after some couldn't be opened, as one a virus scanner holds on
 * Windows: nothing says when they can be, since they didn't change.
 */
internal class ReadRetries(
    private val scope: CoroutineScope,
    private val read: () -> Unit,
) {
    private var job: Job? = null
    private var consecutiveFailures = 0

    /**
     * Waits as long as after as many failed writes, unless it waits already.
     */
    fun onFailed() {
        if (job != null) return
        consecutiveFailures++
        job = scope.launch {
            delay(WriteRetries.delayAfter(consecutiveFailures))
            job = null
            read()
        }
    }

    fun onSucceeded() {
        consecutiveFailures = 0
        job?.cancel()
        job = null
    }
}
