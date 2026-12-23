/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Says that something goes on for as long as it does. That may be an hour, so unlike Material's indicators, which ask for
 * every display frame, it only redraws itself, ten times a second, and every spinner turns on the same frame, so that
 * several cost what one does.
 *
 * @param modifier Gives it a size other than its own.
 */
@Composable
public fun Spinner(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    strokeWidth: Dp = 2.dp,
) {
    val step = remember { mutableLongStateOf(0L) }
    LaunchedEffect(step) {
        while (true) {
            val time = withFrameMillis { it }
            step.longValue = time / STEP_IN_MILLISECONDS
            delay(STEP_IN_MILLISECONDS - time % STEP_IN_MILLISECONDS)
        }
    }
    Spacer(
        modifier.progressSemantics().size(DEFAULT_SIZE).drawBehind {
            val stroke = strokeWidth.toPx()
            val diameter = size.minDimension - stroke
            if (diameter > 0f) {
                drawArc(
                    color = color,
                    startAngle = step.longValue % STEPS_IN_A_TURN * (360f / STEPS_IN_A_TURN),
                    sweepAngle = SWEEP_ANGLE,
                    useCenter = false,
                    topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2),
                    size = Size(diameter, diameter),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        },
    )
}

private const val STEP_IN_MILLISECONDS = 100L
private const val STEPS_IN_A_TURN = 12
private const val SWEEP_ANGLE = 270f
private val DEFAULT_SIZE = 40.dp
