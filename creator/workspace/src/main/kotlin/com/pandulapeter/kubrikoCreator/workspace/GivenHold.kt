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

import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The project's [builds] for whoever goes on with [hold], which somebody else took and keeps until it is given back
 * ([awaitReturn]): the first block runs with it, and those after it with holds of their own.
 */
internal class GivenHold(
    private val builds: ProjectBuilds,
    private val hold: BuildHold,
) : ProjectBuilds {
    private val isTaken = AtomicBoolean(false)
    private val returned = CompletableDeferred<Unit>()

    override suspend fun <T> holding(block: suspend (BuildHold) -> T): T {
        if (!isTaken.compareAndSet(false, true)) return builds.holding(block)
        try {
            return block(hold)
        } finally {
            giveBack()
        }
    }

    /**
     * Gives [hold] back if nothing needs it any more.
     */
    fun giveBack() {
        returned.complete(Unit)
    }

    suspend fun awaitReturn() = returned.await()
}
