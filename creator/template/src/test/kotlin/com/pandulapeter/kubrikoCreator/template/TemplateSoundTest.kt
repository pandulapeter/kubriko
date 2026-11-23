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

import java.io.ByteArrayInputStream
import javax.sound.sampled.AudioSystem
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class TemplateSoundTest {

    @Test
    fun aSoundIsAWaveFileOfItsLengthThatStartsAndEndsSilent() {
        val bytes = TemplateSound("files/sounds/hit.wav", startFrequency = 880f, endFrequency = 1320f, durationInMilliseconds = 60_000).waveBytes()
        AudioSystem.getAudioInputStream(ByteArrayInputStream(bytes)).use { stream ->
            assertEquals(WaveFile.SAMPLE_RATE * 60L, stream.frameLength)
        }
        fun sampleAt(index: Int) = (bytes[44 + index * 2].toInt() and 0xFF) or (bytes[44 + index * 2 + 1].toInt() shl 8)
        val count = (bytes.size - 44) / 2
        assertEquals(0, sampleAt(0))
        assertTrue(abs(sampleAt(count - 1)) <= 1, "it ends at ${sampleAt(count - 1)}, which clicks")
    }

    @Test
    fun aSoundLastsFromAMillisecondToAMinute() {
        listOf(0, -1, 60_001).forEach { duration -> assertFailsWith<IllegalArgumentException> { TemplateSound("files/sounds/a.wav", 440f, 440f, duration) } }
        assertEquals(44 + WaveFile.SAMPLE_RATE / 1_000 * 2, TemplateSound("files/sounds/a.wav", 440f, 440f, 1).waveBytes().size)
    }
}
