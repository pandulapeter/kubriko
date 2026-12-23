/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.session

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import kotlin.concurrent.thread

/**
 * Hands every line this process prints to [onLine], one at a time on another thread, until it ends, or until it is gone
 * after [stop] (which blocks) was asked to end it because the calling coroutine was cancelled.
 *
 * A process it started may outlive it and hold its output open, which can't be told from more output still to come, and a
 * read waiting for that can't be interrupted. So what is printed is read for at most [OUTPUT_WAIT_IN_MILLISECONDS] once the
 * process ended, and its reader is left behind on a daemon thread that ends with the last holder of the output.
 *
 * A failure of [onLine] stops it too, and is thrown.
 *
 * @return The exit code.
 */
public suspend fun Process.readLinesUntilExit(onLine: (String) -> Unit, stop: () -> Unit): Int {
    val lock = Any()
    var isReading = true
    val isRead = CompletableDeferred<Unit>()
    thread(name = "output of process ${pid()}", isDaemon = true) {
        try {
            inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { line -> synchronized(lock) { if (isReading) onLine(line) } }
            }
            isRead.complete(Unit)
        } catch (_: IOException) {
            isRead.complete(Unit)
        } catch (throwable: Throwable) {
            isRead.completeExceptionally(throwable)
        }
    }
    try {
        coroutineScope {
            // A child, so that a failing [onLine] stops the process, which nothing would read any more.
            val reading = launch { isRead.await() }
            try {
                runInterruptible(Dispatchers.IO) { waitFor() }
            } catch (exception: CancellationException) {
                withContext(NonCancellable + Dispatchers.IO) { stop() }
                throw exception
            }
            withTimeoutOrNull(OUTPUT_WAIT_IN_MILLISECONDS) { reading.join() }
            reading.cancel()
        }
    } finally {
        synchronized(lock) { isReading = false }
    }
    return exitValue()
}

/**
 * Long enough to read what a pipe holds on a busy computer, and short enough for Play to feel like it ended.
 */
private const val OUTPUT_WAIT_IN_MILLISECONDS = 2_000L
