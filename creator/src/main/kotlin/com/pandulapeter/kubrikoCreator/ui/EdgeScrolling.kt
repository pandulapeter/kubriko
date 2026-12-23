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

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first

/**
 * Scrolls the list of [listState] on every frame while something dragged over it ([isDragging]) is held at an edge, by the
 * step [stepOf] gives for how near an edge scrolls it and how far it scrolls at most, but for the frames the wheel or a
 * trackpad scrolls it on.
 */
@Composable
internal fun ScrollingAtEdges(
    listState: LazyListState,
    isDragging: Boolean,
    maximumStep: Dp = AUTO_SCROLL_MAXIMUM_STEP,
    stepOf: (edge: Float, maximumStep: Float) -> Float,
) {
    val density = LocalDensity.current
    val currentStepOf by rememberUpdatedState(stepOf)
    LaunchedEffect(listState, isDragging, density) {
        if (!isDragging) return@LaunchedEffect
        val edge = with(density) { AUTO_SCROLL_EDGE.toPx() }
        val maximum = with(density) { maximumStep.toPx() }
        while (true) {
            val step = snapshotFlow { currentStepOf(edge, maximum) }.first { it != 0f }
            withFrameNanos { }
            // At the end of the list, nothing asks for more frames until what is dragged moves.
            if (listState.scrollByUnlessHeld(step) == 0f) snapshotFlow { currentStepOf(edge, maximum) }.first { it != step }
        }
    }
}

/**
 * Scrolls by [step], returning how far that was, or null when the user's own scrolling had the list instead, which cancels
 * this one alone.
 */
private suspend fun LazyListState.scrollByUnlessHeld(step: Float): Float? = try {
    scrollBy(step)
} catch (_: CancellationException) {
    currentCoroutineContext().ensureActive()
    null
}

/**
 * How far a list in [bounds] scrolls on a frame with something held over it at [pointer]: towards the edge it is within
 * [edge] of, faster the closer it is, up to [maximumStep]; zero anywhere else.
 */
internal fun edgeScrollStep(bounds: Rect, pointer: Offset, edge: Float, maximumStep: Float): Float = when {
    !bounds.contains(pointer) -> 0f
    pointer.y < bounds.top + edge -> -maximumStep * (bounds.top + edge - pointer.y) / edge
    pointer.y > bounds.bottom - edge -> maximumStep * (pointer.y - bounds.bottom + edge) / edge
    else -> 0f
}

private val AUTO_SCROLL_EDGE = 40.dp
private val AUTO_SCROLL_MAXIMUM_STEP = 12.dp
