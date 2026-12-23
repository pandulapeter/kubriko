/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.time.Duration
import kotlin.concurrent.thread

/**
 * The [input] of a download, whose read fails once nothing arrives for [timeout]: a connection that is lost without being
 * closed (the Wi-Fi dropped) would otherwise be waited for without end. Closing [input] has to end a read that waits on it,
 * as it does for the one of an HTTP response.
 */
internal class StallGuardedStream(
    private val input: InputStream,
    private val timeout: Duration,
) : FilterInputStream(input) {

    @Volatile
    private var lastReadAt = System.nanoTime()

    @Volatile
    private var isStalled = false
    private val guard = thread(isDaemon = true, name = "Download guard") {
        try {
            while (true) {
                val left = timeout.toNanos() - (System.nanoTime() - lastReadAt)
                if (left <= 0) break
                Thread.sleep(Duration.ofNanos(left).toMillis() + 1)
            }
            isStalled = true
            input.close()
        } catch (_: InterruptedException) {
            // The download ended.
        } catch (_: IOException) {
            // The read that waits hears of it.
        }
    }

    override fun read(): Int = guarded { input.read() }

    override fun read(bytes: ByteArray, offset: Int, length: Int): Int = guarded { input.read(bytes, offset, length) }

    override fun close() {
        guard.interrupt()
        super.close()
    }

    private inline fun guarded(read: () -> Int): Int {
        val result = try {
            read()
        } catch (exception: IOException) {
            throw if (isStalled) stalled() else exception
        }
        if (isStalled) throw stalled()
        lastReadAt = System.nanoTime()
        return result
    }

    private fun stalled() = IOException("The download stopped arriving.")
}
