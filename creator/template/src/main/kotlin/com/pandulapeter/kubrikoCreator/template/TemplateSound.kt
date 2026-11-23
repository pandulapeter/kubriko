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

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * A sound a template's game plays, made as the project is created rather than shipped, so the template holds only text:
 * a tone gliding from [startFrequency] to [endFrequency] (in hertz) over [durationInMilliseconds], fading out.
 *
 * @param path Where it goes, from the game's `composeResources` (`files/sounds/hit.wav`).
 */
public data class TemplateSound(
    val path: String,
    val startFrequency: Float,
    val endFrequency: Float,
    val durationInMilliseconds: Int,
) {
    /**
     * The sound as a WAV file.
     */
    internal fun waveBytes(): ByteArray {
        val count = WaveFile.SAMPLE_RATE * durationInMilliseconds / 1_000
        var phase = 0.0
        val samples = FloatArray(count) { index ->
            val progress = index.toDouble() / count
            phase += 2 * PI * (startFrequency + (endFrequency - startFrequency) * progress) / WaveFile.SAMPLE_RATE
            // A quick fade-in keeps the start from clicking; the fade-out makes it a blip rather than a beep.
            val envelope = minOf(1.0, index / FADE_IN_SAMPLES) * exp(-FADE_OUT_RATE * progress)
            (sin(phase) * envelope * VOLUME).toFloat()
        }
        return WaveFile.bytesOf(samples)
    }

    private companion object {
        const val FADE_IN_SAMPLES = 64.0
        const val FADE_OUT_RATE = 4.0
        const val VOLUME = 0.6
    }
}
