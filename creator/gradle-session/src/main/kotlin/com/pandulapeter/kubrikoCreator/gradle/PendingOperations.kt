/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.gradle

import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.time.Duration
import kotlin.time.TimeSource

/**
 * The operations of a connection that haven't ended yet: closing it waits for all of them without a limit, so it may be
 * closed only once none is left, which a cancelled one that Gradle never confirms would hold up for good.
 */
internal class PendingOperations {
    private val outcomes = ConcurrentLinkedQueue<ToolingOutcome<*>>()

    /**
     * Follows the operation reporting to [outcome] from its [start], unless that throws, since it never ends then.
     */
    fun follow(outcome: ToolingOutcome<*>, start: () -> Unit) {
        outcomes.removeIf { it.hasEnded }
        outcomes += outcome
        try {
            start()
        } catch (throwable: Throwable) {
            outcomes -= outcome
            throw throwable
        }
    }

    /**
     * Blocks the calling thread until every operation ended, for at most [timeout] in all.
     *
     * @return Whether they did, including those that ended only after their own wait was given up.
     */
    fun awaitEnd(timeout: Duration): Boolean {
        val deadline = TimeSource.Monotonic.markNow() + timeout
        return outcomes.all { it.awaitEnd((-deadline.elapsedNow()).coerceAtLeast(Duration.ZERO)) }
    }
}
