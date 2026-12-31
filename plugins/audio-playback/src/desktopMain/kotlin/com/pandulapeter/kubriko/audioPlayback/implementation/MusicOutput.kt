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
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.LineUnavailableException
import javax.sound.sampled.SourceDataLine

/**
 * Where a track is heard: a line of the audio device, opened for the first sample, and again after the device went away.
 * It tells when the device takes no more samples, which JLayer's own device ignores.
 *
 * @param openLine Returns a started line, or `null` when no device takes the format.
 */
internal class MusicOutput(
    private val openLine: (AudioFormat) -> SourceDataLine?,
) : AutoCloseable {
    private var line: SourceDataLine? = null
    private var bytes = ByteArray(0)

    /**
     * Blocks until the line has room for [samples], and returns whether it took them all. When it didn't, or there is no
     * line to be had, the next call tries another one.
     */
    fun write(samples: SampleBuffer): Boolean {
        val line = line ?: openLine(samples.format()).also { line = it } ?: return false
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

    /** Cuts whatever the line hasn't played yet. */
    override fun close() {
        runCatching { line?.close() }
        line = null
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
