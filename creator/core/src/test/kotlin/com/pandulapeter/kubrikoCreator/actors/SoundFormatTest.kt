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

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SoundFormatTest {

    private fun wav(sampleRate: Int): ByteArray {
        val format = AudioFormat(sampleRate.toFloat(), 16, 2, true, false)
        val file = ByteArrayOutputStream()
        AudioSystem.write(AudioInputStream(ByteArrayInputStream(ByteArray(40)), format, 10), AudioFileFormat.Type.WAVE, file)
        return file.toByteArray()
    }

    @Test
    fun theSampleRateIsTheOneTheFileWasWrittenWith() = listOf(8_000, 44_100, 48_000, 96_000, 192_000).forEach { sampleRate ->
        assertEquals(sampleRate, SoundFormat.sampleRateOf(wav(sampleRate)))
    }

    @Test
    fun theSampleRateIsFoundAfterAChunkOfAnOddSize() {
        val file = wav(96_000)
        val list = "LIST".toByteArray() + byteArrayOf(3, 0, 0, 0) + "abc\u0000".toByteArray()
        assertEquals(96_000, SoundFormat.sampleRateOf(file.copyOf(12) + list + file.drop(12)))
    }

    @Test
    fun aFileCutShortOrWithAnEndlessChunkHasNoSampleRate() {
        val file = wav(96_000)
        for (size in 0..27) assertNull(SoundFormat.sampleRateOf(file.copyOf(size)), "$size bytes")
        assertNull(SoundFormat.sampleRateOf(file.copyOf(12) + "LIST".toByteArray() + byteArrayOf(-1, -1, -1, -1) + file.drop(12)))
    }
}
