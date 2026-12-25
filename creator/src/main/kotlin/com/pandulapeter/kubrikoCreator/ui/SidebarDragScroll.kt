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
import androidx.compose.ui.unit.dp

/**
 * Scrolls the sidebar's list while something is held near its top or bottom edge, so that it can be dropped in a folder out
 * of view.
 */
@Composable
internal fun Modifier.scrolledWhileDraggedOver(listState: LazyListState, dragState: SidebarDragState): Modifier {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    ScrollingAtEdges(listState, isDragging = dragState.dragged != null, maximumStep = 24.dp) { edge, maximumStep -> edgeScrollStep(bounds, dragState.pointer, edge, maximumStep) }
    return onGloballyPositioned { bounds = it.boundsInRoot() }
}
