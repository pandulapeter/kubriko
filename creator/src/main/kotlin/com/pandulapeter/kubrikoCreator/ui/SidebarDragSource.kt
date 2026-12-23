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

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot

/**
 * Lets the element be dragged as [dragged] into a folder or the open Scene, reporting the pointer to [state] in root
 * coordinates. Its row stays composed while it is dragged, so that the list can be scrolled to a folder out of view, and the
 * drag ends with the row when that goes.
 */
@Composable
internal fun Modifier.sidebarDragSource(state: SidebarDragState, dragged: SidebarDragState.Dragged): Modifier {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val currentDragged by rememberUpdatedState(dragged)
    val pin = rememberDragPin(onLost = state::cancel)
    return onGloballyPositioned { origin = it.positionInRoot() }.pointerInput(state) {
        detectDragGestures(
            onDragStart = {
                pin.hold()
                state.start(currentDragged, origin + it)
            },
            onDragEnd = {
                pin.release()
                state.end()
            },
            onDragCancel = {
                pin.release()
                state.cancel()
            },
            onDrag = { change, _ ->
                change.consume()
                state.moveTo(origin + change.position)
            },
        )
    }
}
