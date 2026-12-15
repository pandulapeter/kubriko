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

import org.gradle.tooling.BuildCancelledException
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

class PendingOperationsTest {
    private val operations = PendingOperations()

    private fun started() = ToolingOutcome<Unit>(cancel = {}).also { operations.follow(it) {} }

    @Test
    fun aConnectionWithoutOperationsIsClosedAtOnce() {
        assertTrue(operations.awaitEnd(Duration.ZERO))
    }

    @Test
    fun anOperationThatNeverEndsIsWaitedForOnlyUntilTheTimeout() {
        started().onComplete(Unit)
        started()
        assertFalse(operations.awaitEnd(50.milliseconds))
    }

    @Test
    fun anOperationThatEndsMeanwhileIsWaitedFor() {
        val outcome = started()
        val stopping = thread { outcome.onFailure(BuildCancelledException("Cancelled.")) }
        assertTrue(operations.awaitEnd(1.minutes))
        stopping.join()
    }

    @Test
    fun anOperationThatEndsAfterItWasGivenUpNoLongerKeepsTheConnectionOpen() {
        val outcome = started()
        assertFalse(operations.awaitEnd(Duration.ZERO))
        outcome.onFailure(BuildCancelledException("Cancelled."))
        assertTrue(operations.awaitEnd(Duration.ZERO))
    }

    @Test
    fun anOperationThatCouldNotStartIsNotWaitedFor() {
        assertFailsWith<IllegalStateException> { operations.follow(ToolingOutcome<Unit>(cancel = {})) { error("Closed.") } }
        assertTrue(operations.awaitEnd(Duration.ZERO))
    }
}
