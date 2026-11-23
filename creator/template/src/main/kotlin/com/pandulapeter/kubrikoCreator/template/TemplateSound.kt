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
 * @param durationInMilliseconds How long it lasts, from a millisecond to a minute.
 */
public data class TemplateSound(
    val path: String,
    val startFrequency: Float,
    val endFrequency: Float,
    val durationInMilliseconds: Int,
) {
    init {
        require(durationInMilliseconds in 1..MAXIMUM_DURATION_IN_MILLISECONDS) { "A sound lasts from 1 to $MAXIMUM_DURATION_IN_MILLISECONDS milliseconds, not $durationInMilliseconds." }
    }

    /**
     * The sound as a WAV file.
     */
    internal fun waveBytes(): ByteArray {
        val count = (WaveFile.SAMPLE_RATE.toLong() * durationInMilliseconds / 1_000).toInt().coerceAtLeast(1)
        var phase = 0.0
        val samples = FloatArray(count) { index ->
            val progress = index.toDouble() / count
            phase += 2 * PI * (startFrequency + (endFrequency - startFrequency) * progress) / WaveFile.SAMPLE_RATE
            // Quick fades at both ends keep it from clicking; the decay in between makes it a blip rather than a beep.
            val envelope = minOf(1.0, index / EDGE_FADE_SAMPLES, (count - 1 - index) / EDGE_FADE_SAMPLES) * exp(-FADE_OUT_RATE * progress)
            (sin(phase) * envelope * VOLUME).toFloat()
        }
        return WaveFile.bytesOf(samples)
    }

    private companion object {
        const val MAXIMUM_DURATION_IN_MILLISECONDS = 60_000
        const val EDGE_FADE_SAMPLES = 64.0
        const val FADE_OUT_RATE = 4.0
        const val VOLUME = 0.6
    }
}
