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

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import com.pandulapeter.kubrikoCreator.ui.ScrollingAtEdges

/**
 * Makes the element, a list of rows laid out in full inside an item of the lazy list of [scrollState], where items
 * dragged with [state] are dropped: its part in view is where they land, and the lazy list scrolls while an item is held
 * near an edge of that part that hides more of the rows.
 */
@Composable
internal fun Modifier.scrolledListDropTarget(
    state: ListDragState<*>,
    scrollState: LazyListState,
): Modifier {
    var whole by remember { mutableStateOf(Rect.Zero) }
    ScrollingAtEdges(scrollState, isDragging = state.dragged != null) { edge, maximumStep ->
        state.listBounds?.let { visible -> towardsHiddenRows(state.autoScrollStep(edge, maximumStep), visible, whole) } ?: 0f
    }
    return onGloballyPositioned { coordinates ->
        state.listBounds = coordinates.boundsInRoot()
        whole = Rect(coordinates.positionInRoot(), coordinates.size.toSize())
    }
}

/**
 * [step] where it scrolls towards rows the list's [visible] part (of its [whole] bounds) hides, otherwise zero, so a list
 * shown in full never scrolls what is around it.
 */
internal fun towardsHiddenRows(step: Float, visible: Rect, whole: Rect) = when {
    step < 0f && whole.top < visible.top -> step
    step > 0f && whole.bottom > visible.bottom -> step
    else -> 0f
}
