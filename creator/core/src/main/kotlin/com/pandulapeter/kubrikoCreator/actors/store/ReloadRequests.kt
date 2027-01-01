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

/**
 * The reload that a change made outside asks for, which waits while [mayStart] says no or a change is being made ([holding]):
 * taken in the middle of one, it would put definitions in memory that the change, validated before, then writes over as if
 * they had been looked at, while what was never read is kept ([OverwrittenDefinitions]).
 *
 * @param start Starts the reload, which asks for it again ([request]) if it can't be taken after all.
 */
internal class ReloadRequests(
    private val mayStart: () -> Boolean,
    private val start: () -> Unit,
) {
    private var isRequested = false
    private var holdCount = 0
    val isHeld: Boolean get() = holdCount > 0

    /**
     * Has the definitions read again once [startRequested] is called when they may be.
     */
    fun request() {
        isRequested = true
    }

    fun startRequested() {
        if (!isRequested || isHeld || !mayStart()) return
        isRequested = false
        start()
    }

    suspend fun <T> holding(change: suspend () -> T): T {
        holdCount++
        try {
            return change()
        } finally {
            holdCount--
            startRequested()
        }
    }
}
