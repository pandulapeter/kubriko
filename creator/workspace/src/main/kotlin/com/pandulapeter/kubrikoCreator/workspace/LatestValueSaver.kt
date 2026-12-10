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

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * Writes the latest of the values [save] is given with [write], one at a time on [ioDispatcher], skipping the ones a newer
 * value replaced before it was written. [beforeFirstWrite] runs first, so what is kept can be read before anything
 * replaces it. [closeAndFlush] writes what is left before the workspace's scope is cancelled.
 */
internal class LatestValueSaver<T>(
    scope: CoroutineScope,
    ioDispatcher: CoroutineDispatcher,
    beforeFirstWrite: suspend () -> Unit = {},
    write: (T) -> Unit,
) {
    private val values = Channel<T>(Channel.CONFLATED)
    private val writing = scope.launch(ioDispatcher) {
        beforeFirstWrite()
        for (value in values) write(value)
    }

    /**
     * Writes [value] in place of any value not written yet. Ignored once closed.
     */
    fun save(value: T) {
        values.trySend(value)
    }

    /**
     * Writes the value not written yet, if there is one, and stops: every later [save] is ignored.
     */
    suspend fun closeAndFlush() {
        values.close()
        writing.join()
    }
}
