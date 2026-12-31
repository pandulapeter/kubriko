/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.testFixtures

import kotlinx.coroutines.test.runTest
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Runs [block] with a default uncaught-exception handler that records every exception into the list passed to it,
 * then restores the previous handler. What it recorded doesn't fail a later `runTest`, which reports every exception a
 * coroutine left uncaught since the one before it, whichever test that was in. So [block] has to wait until the
 * exceptions it expects are recorded. An exception it didn't record fails this function, or is suppressed by the failure
 * of [block], if that failed itself.
 *
 * Do not use it inside `runTest`: `kotlinx-coroutines-test` captures coroutine exceptions before the default
 * handler sees them.
 */
fun <T> recordingUncaughtExceptions(block: (recorded: List<Throwable>) -> T): T {
    val recorded = CopyOnWriteArrayList<Throwable>()
    val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { _, throwable -> recorded.add(throwable) }
    val result = runCatching { block(recorded) }
    Thread.setDefaultUncaughtExceptionHandler(previousHandler)
    runCatching { discardFromCoroutinesTest(recorded) }.onFailure { leftover ->
        result.exceptionOrNull()?.addSuppressed(leftover) ?: throw leftover
    }
    return result.getOrThrow()
}

/**
 * An empty `runTest` takes over everything `kotlinx-coroutines-test` has collected, and fails with it as suppressed
 * exceptions. That failure is passed on if any of them is not among [expected].
 */
private fun discardFromCoroutinesTest(expected: List<Throwable>) = try {
    runTest { }
} catch (failure: IllegalStateException) {
    if (failure.suppressed.any { collected -> expected.none { it === collected } }) throw failure else Unit
}
