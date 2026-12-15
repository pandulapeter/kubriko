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

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.future.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.gradle.tooling.GradleConnectionException
import org.gradle.tooling.ResultHandler
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The outcome of a Tooling API operation, which is handed this as its [ResultHandler]. Waiting for it, from a coroutine
 * or a thread, cancels the operation through [cancel] when the wait is cancelled or interrupted, and waits on until Gradle
 * stopped it, so nothing the operation does outlives the wait, but for at most [stopTimeout], since a daemon that is stuck
 * never confirms it.
 */
public class ToolingOutcome<T>(
    private val cancel: () -> Unit,
    private val stopTimeout: Duration = STOP_TIMEOUT,
) : ResultHandler<T> {
    private val outcome = CompletableFuture<T>()

    /**
     * Whether the operation ended, however it did.
     */
    public val hasEnded: Boolean get() = outcome.isDone

    override fun onComplete(result: T) {
        outcome.complete(result)
    }

    override fun onFailure(failure: GradleConnectionException) {
        outcome.completeExceptionally(failure)
    }

    /**
     * The operation's result, or what it failed with, thrown as it is.
     *
     * @param onGivenUp Called when Gradle didn't stop the cancelled operation in time, so it may still run.
     * @throws CancellationException When the calling coroutine is cancelled, once Gradle stopped the operation, or didn't
     *   in time.
     */
    public suspend fun await(onGivenUp: () -> Unit = {}): T = try {
        outcome.copy().await()
    } catch (exception: CancellationException) {
        cancel()
        withContext(NonCancellable) { withTimeoutOrNull(stopTimeout) { stopped().await() } } ?: onGivenUp()
        throw exception
    }

    /**
     * The operation's result, or what it failed with, thrown as it is, blocking the calling thread.
     *
     * @throws InterruptedException When the calling thread is interrupted, once Gradle stopped the operation, or
     *   didn't in time.
     */
    public fun awaitBlocking(): T = try {
        outcome.get()
    } catch (exception: InterruptedException) {
        cancel()
        awaitEnd(stopTimeout)
        throw exception
    } catch (exception: ExecutionException) {
        throw exception.cause ?: exception
    }

    /**
     * Blocks the calling thread until the operation ended, however it did, for at most [timeout].
     *
     * @return Whether it ended.
     */
    internal fun awaitEnd(timeout: Duration): Boolean {
        stopped().completeOnTimeout(Unit, timeout.inWholeMilliseconds, TimeUnit.MILLISECONDS).join()
        return hasEnded
    }

    /**
     * Completes once the operation ended, however it did, without affecting it.
     */
    private fun stopped() = outcome.handle { _, _ -> }

    public companion object {
        /**
         * How long Gradle may take to confirm that it stopped an operation before it isn't waited for any longer.
         */
        public val STOP_TIMEOUT: Duration = 30.seconds
    }
}
