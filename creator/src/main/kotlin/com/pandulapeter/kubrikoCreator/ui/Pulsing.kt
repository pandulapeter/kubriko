/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos

/**
 * Fades this element down to [minimumAlpha] and back while [isPulsing], each way taking [halfPeriodInMilliseconds]. It may
 * go on for an hour, so it only redraws the element, a few times a second, rather than asking for every display frame.
 */
@Composable
internal fun Modifier.pulsing(
    isPulsing: Boolean,
    minimumAlpha: Float,
    halfPeriodInMilliseconds: Int,
): Modifier {
    val pulse = remember { mutableFloatStateOf(1f) }
    LaunchedEffect(isPulsing, minimumAlpha, halfPeriodInMilliseconds) {
        pulse.floatValue = 1f
        var elapsed = 0L
        while (isPulsing) {
            delay(PULSE_STEP_IN_MILLISECONDS)
            elapsed += PULSE_STEP_IN_MILLISECONDS
            pulse.floatValue = pulseAlpha(elapsed, minimumAlpha, halfPeriodInMilliseconds)
        }
    }
    return graphicsLayer { alpha = pulse.floatValue }
}

internal fun pulseAlpha(elapsedInMilliseconds: Long, minimumAlpha: Float, halfPeriodInMilliseconds: Int): Float {
    val down = (1 - cos(PI * elapsedInMilliseconds / halfPeriodInMilliseconds)) / 2
    return (1 - (1 - minimumAlpha) * down).toFloat()
}

private const val PULSE_STEP_IN_MILLISECONDS = 100L
