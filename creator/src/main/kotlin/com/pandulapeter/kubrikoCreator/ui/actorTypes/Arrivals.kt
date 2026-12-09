/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion

/**
 * Whether the list or the part remembering it ([rememberArrivals]) has been shown yet, so that the rows added to it, or
 * a field swapped in, fade in ([fadesInOnArrival]) while what it is first shown with doesn't.
 */
@Stable
internal class Arrivals {
    var isShown = false
}

@Composable
internal fun rememberArrivals(): Arrivals {
    val arrivals = remember { Arrivals() }
    SideEffect { arrivals.isShown = true }
    return arrivals
}

/**
 * Fades this element in with [CreatorMotion] if it is composed after [arrivals]' part was first shown.
 */
@Composable
internal fun Modifier.fadesInOnArrival(arrivals: Arrivals): Modifier {
    val alpha = remember { Animatable(if (arrivals.isShown) 0f else 1f) }
    LaunchedEffect(alpha) { alpha.animateTo(1f, CreatorMotion.medium()) }
    return graphicsLayer { this.alpha = alpha.value }
}
