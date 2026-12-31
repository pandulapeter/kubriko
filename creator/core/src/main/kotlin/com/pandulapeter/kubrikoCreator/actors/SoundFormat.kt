/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * What the header of a sound, a WAV file, says of it.
 *
 * @param sampleRate In Hz.
 * @param frameCount How many samples each of its channels has, or 0 for one compressed in blocks (such as ADPCM), whose
 *   length isn't judged.
 */
public data class SoundFormat(
    val sampleRate: Int,
    val channelCount: Int,
    val frameCount: Long,
) {
    /**
     * How long it is and how much of it Android plays, in seconds to a tenth: rounded up and down, so that they never say
     * the same of one that is too long.
     */
    public val secondsText: String get() = tenthsText((frameCount * TENTHS + sampleRate - 1) / sampleRate)
    public val secondsOnAndroidText: String get() = tenthsText(minOf(frameCount, MAXIMUM_DECODED_SIZE / decodedFrameSize) * TENTHS / sampleRate)

    private val decodedFrameSize get() = channelCount * BYTES_PER_DECODED_SAMPLE

    /**
     * Why Android doesn't play all of it, while every other platform does.
     */
    public val problems: List<SoundProblem>
        get() = buildList {
            if (sampleRate > MAXIMUM_SAMPLE_RATE) add(SoundProblem.SAMPLE_RATE)
            if (frameCount * decodedFrameSize > MAXIMUM_DECODED_SIZE) add(SoundProblem.LENGTH)
        }

    public companion object {
        /**
         * The highest sample rate Android 10 loads.
         */
        public const val MAXIMUM_SAMPLE_RATE: Int = 48_000

        private const val MAXIMUM_DECODED_SIZE = 1024L * 1024
        private const val BYTES_PER_DECODED_SAMPLE = 2
        private const val TENTHS = 10
        private const val FILE_HEADER_SIZE = 12
        private const val CHUNK_HEADER_SIZE = 8
        private const val FORMAT_SIZE = 16

        /**
         * How many chunks the format and the samples are looked for in: a sound has a handful, and a broken file could have
         * one in every 8 bytes.
         */
        private const val MAXIMUM_CHUNK_COUNT = 64

        /**
         * The format of the sound in [file], or null if it can't be read or doesn't say. Reads the header alone. Blocks.
         */
        public fun of(file: File): SoundFormat? = try {
            RandomAccessFile(file, "r").use(::read)
        } catch (_: IOException) {
            null
        }

        private fun read(file: RandomAccessFile): SoundFormat? {
            val header = file.readBuffer(FILE_HEADER_SIZE)
            if (header.name(at = 0) != "RIFF" || header.name(at = 8) != "WAVE") return null
            var format: SoundFormat? = null
            var frameSize = 0
            var chunk = FILE_HEADER_SIZE.toLong()
            repeat(MAXIMUM_CHUNK_COUNT) {
                if (chunk + CHUNK_HEADER_SIZE > file.length()) return format
                file.seek(chunk)
                val chunkHeader = file.readBuffer(CHUNK_HEADER_SIZE)
                val name = chunkHeader.name(at = 0)
                val size = chunkHeader.getInt(4).toLong() and 0xFFFFFFFFL
                if (name == "fmt ") {
                    val fields = file.readBuffer(FORMAT_SIZE)
                    val channelCount = fields.unsignedShort(at = 2)
                    val sampleRate = fields.getInt(4)
                    if (channelCount == 0 || sampleRate <= 0) return null
                    format = SoundFormat(sampleRate, channelCount, frameCount = 0)
                    val sampleSize = (fields.unsignedShort(at = 14) + 7) / 8
                    // Blocks of compressed samples are of another size than one sample of each channel.
                    frameSize = fields.unsignedShort(at = 12).takeIf { it == channelCount * sampleSize } ?: 0
                } else if (name == "data") {
                    // One recorded into a pipe has no size, or an endless one.
                    val rest = file.length() - file.filePointer
                    val dataSize = if (size == 0L) rest else minOf(size, rest)
                    return if (frameSize == 0) format else format?.copy(frameCount = dataSize / frameSize)
                }
                // Chunks are padded to an even size.
                chunk += CHUNK_HEADER_SIZE + size + size % 2
            }
            return format
        }

        private fun tenthsText(tenths: Long) = "${tenths / TENTHS}.${tenths % TENTHS}"

        private fun RandomAccessFile.readBuffer(size: Int) = ByteBuffer.wrap(ByteArray(size).also(::readFully)).order(ByteOrder.LITTLE_ENDIAN)

        private fun ByteBuffer.name(at: Int) = String(array(), at, 4, Charsets.US_ASCII)

        private fun ByteBuffer.unsignedShort(at: Int) = getShort(at).toInt() and 0xFFFF
    }
}
