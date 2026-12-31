/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.audioPlayback.implementation

import javazoom.jl.decoder.SampleBuffer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.LineUnavailableException
import javax.sound.sampled.SourceDataLine
import kotlin.time.Duration

/**
 * Where a track is heard: a line of the audio device, opened for the first sample, and again after the device went away.
 * It tells when the device takes no more samples, which JLayer's own device ignores.
 *
 * Opening and closing a line get coroutines of their own, as the device may keep either waiting for as long as it likes.
 *
 * @param deviceDispatcher Runs those coroutines, so it has to allow blocking.
 * @param openLine Returns a started line, or `null` when no device takes the format.
 */
internal class MusicOutput(
    private val deviceDispatcher: CoroutineDispatcher,
    private val openLine: suspend (AudioFormat) -> SourceDataLine?,
) : AutoCloseable {
    private var line: SourceDataLine? = null
    private var attempt: Deferred<SourceDataLine?>? = null
    private var bytes = ByteArray(0)

    /** Whether a line is still being opened, so that the next [open] may get it. */
    val isOpening get() = attempt != null

    /**
     * Opens a line for [samples] and those that follow, unless there is one, and returns whether there is by then. Suspends for no
     * longer than [patience].
     */
    suspend fun open(samples: SampleBuffer, patience: Duration): Boolean {
        if (line != null) return true
        val attempt = attempt ?: samples.format().let { format ->
            CoroutineScope(deviceDispatcher).async { openLine(format) }
        }.also { attempt = it }
        if (patience.isPositive()) withTimeoutOrNull(patience) { attempt.join() }
        if (attempt.isCompleted) {
            this.attempt = null
            line = attempt.await()
        }
        return line != null
    }

    /**
     * Blocks until the line has room for [samples], and returns whether it took them all. When it didn't, it is gone, and another one
     * has to be opened.
     */
    fun write(samples: SampleBuffer): Boolean {
        val line = line ?: return false
        val byteCount = fillBytes(samples)
        // A line only gives up early when its device is lost, as nothing here stops or flushes one that is being written.
        val isWritten = line.write(bytes, 0, byteCount) == byteCount
        if (!isWritten) close()
        return isWritten
    }

    private fun SampleBuffer.format() = AudioFormat(sampleFrequency.toFloat(), Short.SIZE_BITS, channelCount, true, false)

    private fun fillBytes(samples: SampleBuffer): Int {
        val byteCount = samples.bufferLength * Short.SIZE_BYTES
        if (bytes.size < byteCount) {
            bytes = ByteArray(byteCount)
        }
        val buffer = samples.buffer
        for (index in 0 until samples.bufferLength) {
            val sample = buffer[index].toInt()
            bytes[index * 2] = sample.toByte()
            bytes[index * 2 + 1] = (sample shr 8).toByte()
        }
        return byteCount
    }

    /** Blocks until everything written has been heard. */
    fun drain() {
        line?.drain()
    }

    /** Cuts whatever the line hasn't played yet. One that is still being opened is closed as soon as it is. */
    override fun close() {
        val line = line
        val attempt = attempt
        if (line == null && attempt == null) return
        this.line = null
        this.attempt = null
        CoroutineScope(deviceDispatcher).launch {
            runCatching { (line ?: attempt?.await())?.close() }
        }
    }
}

internal fun openMusicLine(format: AudioFormat): SourceDataLine? {
    var line: SourceDataLine? = null
    return try {
        line = AudioSystem.getSourceDataLine(format)
        line.open(format)
        line.start()
        line
    } catch (_: LineUnavailableException) {
        null
    } catch (_: RuntimeException) {
        line?.close()
        null
    } catch (_: LinkageError) {
        null
    }
}
