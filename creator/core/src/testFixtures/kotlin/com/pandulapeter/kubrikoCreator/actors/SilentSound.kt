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

/**
 * A WAV file of silence.
 */
public fun silentSound(sampleRate: Int = 48_000, channelCount: Int = 2, bitsPerSample: Int = 16, frameCount: Int = 10): ByteArray {
    val format = AudioFormat(sampleRate.toFloat(), bitsPerSample, channelCount, true, false)
    val samples = ByteArrayInputStream(ByteArray(frameCount * format.frameSize))
    return ByteArrayOutputStream().also { AudioSystem.write(AudioInputStream(samples, format, frameCount.toLong()), AudioFileFormat.Type.WAVE, it) }.toByteArray()
}
