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

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * What the header of a sound, a WAV file, says of it.
 */
public object SoundFormat {

    /**
     * The highest sample rate, in Hz, a sound can have for every device the game runs on to play it: Android 10 loads none
     * above it, and is silent instead.
     */
    public const val MAXIMUM_SAMPLE_RATE: Int = 48_000

    /**
     * The sample rate of the WAV file holding [bytes], in Hz, or null if it doesn't say.
     */
    public fun sampleRateOf(bytes: ByteArray): Int? {
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var chunk = FIRST_CHUNK
        while (chunk + CHUNK_HEADER_SIZE + SAMPLE_RATE_OFFSET + Int.SIZE_BYTES <= bytes.size) {
            if (String(bytes, chunk.toInt(), CHUNK_NAME_SIZE, Charsets.US_ASCII) == "fmt ") return buffer.getInt((chunk + CHUNK_HEADER_SIZE + SAMPLE_RATE_OFFSET).toInt())
            val size = buffer.getInt(chunk.toInt() + CHUNK_NAME_SIZE).toLong() and 0xFFFFFFFFL
            // Chunks are padded to an even size.
            chunk += CHUNK_HEADER_SIZE + size + size % 2
        }
        return null
    }

    private const val FIRST_CHUNK = 12L
    private const val CHUNK_NAME_SIZE = 4
    private const val CHUNK_HEADER_SIZE = 8
    private const val SAMPLE_RATE_OFFSET = 4
}
