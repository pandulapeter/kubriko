/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

import java.io.ByteArrayOutputStream

/**
 * Writes sounds as WAV files the audio plugin plays on every platform: 16-bit mono PCM, at most 48 kHz as Android needs.
 */
internal object WaveFile {
    const val SAMPLE_RATE = 22_050
    private const val BITS_PER_SAMPLE = 16
    private const val HEADER_SIZE = 44

    /**
     * The WAV file of [samples], each from -1 to 1, at [SAMPLE_RATE].
     */
    fun bytesOf(samples: FloatArray): ByteArray {
        val dataSize = samples.size * BITS_PER_SAMPLE / 8
        val out = ByteArrayOutputStream(HEADER_SIZE + dataSize)
        fun text(value: String) = out.write(value.toByteArray(Charsets.US_ASCII))
        fun int(value: Int) = repeat(4) { out.write(value ushr (it * 8) and 0xFF) }
        fun short(value: Int) = repeat(2) { out.write(value ushr (it * 8) and 0xFF) }
        text("RIFF")
        int(HEADER_SIZE - 8 + dataSize)
        text("WAVE")
        text("fmt ")
        int(16)
        short(1)
        short(1)
        int(SAMPLE_RATE)
        int(SAMPLE_RATE * BITS_PER_SAMPLE / 8)
        short(BITS_PER_SAMPLE / 8)
        short(BITS_PER_SAMPLE)
        text("data")
        int(dataSize)
        samples.forEach { short((it.coerceIn(-1f, 1f) * Short.MAX_VALUE).toInt()) }
        return out.toByteArray()
    }
}
