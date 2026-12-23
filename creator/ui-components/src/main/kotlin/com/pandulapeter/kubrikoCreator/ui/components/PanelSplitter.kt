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

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.Res
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.panel_resize
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.panel_resize_height
import org.jetbrains.compose.resources.stringResource
import java.awt.Cursor

/**
 * The edge between a side panel and what is beside it: a divider that can be dragged to resize the panel (on the [side]
 * of the divider it is on) and double-clicked to give it its default width again. The keys reach it too: the arrows move it,
 * and Enter does what a double click does.
 *
 * @param onDrag Called with how much the panel grows, in dp (negative when it shrinks).
 */
@Composable
public fun PanelSplitter(
    onDrag: (deltaInDp: Float) -> Unit,
    onDragStopped: () -> Unit,
    onReset: () -> Unit,
    side: PanelSide,
) {
    val density = LocalDensity.current.density
    val isVertical = side == PanelSide.BOTTOM
    var isFocused by remember { mutableStateOf(false) }
    val description = stringResource(if (isVertical) Res.string.panel_resize_height else Res.string.panel_resize)
    Box(
        modifier = Modifier
            .zIndex(1f)
            .then(if (isVertical) Modifier.height(1.dp).fillMaxWidth() else Modifier.width(1.dp).fillMaxHeight()),
    ) {
        if (isFocused) {
            Box((if (isVertical) Modifier.requiredHeight(FOCUSED_LINE).fillMaxWidth() else Modifier.requiredWidth(FOCUSED_LINE).fillMaxHeight()).background(MaterialTheme.colorScheme.primary))
        } else if (isVertical) {
            HorizontalDivider()
        } else {
            VerticalDivider()
        }
        Box(
            modifier = Modifier
                .then(if (isVertical) Modifier.requiredHeight(HANDLE_SIZE).fillMaxWidth() else Modifier.requiredWidth(HANDLE_SIZE).fillMaxHeight())
                .pointerHoverIcon(PointerIcon(Cursor(if (isVertical) Cursor.N_RESIZE_CURSOR else Cursor.E_RESIZE_CURSOR)))
                .draggable(
                    state = rememberDraggableState { deltaInPixels ->
                        val deltaInDp = deltaInPixels / density
                        onDrag(if (side == PanelSide.START) deltaInDp else -deltaInDp)
                    },
                    orientation = if (isVertical) Orientation.Vertical else Orientation.Horizontal,
                    onDragStopped = { onDragStopped() },
                )
                .pointerInput(onReset) { detectTapGestures(onDoubleTap = { onReset() }) }
                .onFocusChanged { isFocused = it.isFocused }
                .onKeyEvent { event ->
                    val growth = side.growthOf(event.key)
                    val isReset = event.key == Key.Enter || event.key == Key.NumPadEnter
                    if (event.type == KeyEventType.KeyDown) {
                        if (isReset) onReset()
                        if (growth != 0f) {
                            onDrag(growth)
                            onDragStopped()
                        }
                    }
                    isReset || growth != 0f
                }
                .focusable()
                .semantics { contentDescription = description },
        )
    }
}

/**
 * How much an arrow key makes the panel on this side of its splitter grow, in dp: the splitter moves the way of the arrow.
 */
private fun PanelSide.growthOf(key: Key) = when (key) {
    Key.DirectionRight -> if (this == PanelSide.START) KEY_STEP_IN_DP else if (this == PanelSide.END) -KEY_STEP_IN_DP else 0f
    Key.DirectionLeft -> if (this == PanelSide.START) -KEY_STEP_IN_DP else if (this == PanelSide.END) KEY_STEP_IN_DP else 0f
    Key.DirectionUp -> if (this == PanelSide.BOTTOM) KEY_STEP_IN_DP else 0f
    Key.DirectionDown -> if (this == PanelSide.BOTTOM) -KEY_STEP_IN_DP else 0f
    else -> 0f
}

private const val KEY_STEP_IN_DP = 16f

private val FOCUSED_LINE = 2.dp

/**
 * How wide the grip of a splitter is: it lies over the edges of the panels on both sides of its one-pixel line, so their
 * backgrounds reach the line while it stays easy to grab.
 */
private val HANDLE_SIZE = 8.dp

/**
 * The [PanelSplitter] of the panel whose width [state] holds, in [row].
 */
@Composable
public fun PanelSplitter(
    state: PanelWidthState,
    row: PanelRow,
): Unit = PanelSplitter(
    onDrag = { state.onDrag(it, row) },
    onDragStopped = state::onDragStopped,
    onReset = state::onReset,
    side = state.panel.side,
)

/**
 * The [PanelSplitter] above the panel whose height [state] holds, in a column [availableHeight] tall. [onDrag] hears every
 * drag before the panel follows it (a closed panel opens on it).
 */
@Composable
public fun PanelSplitter(
    state: PanelHeightState,
    availableHeight: Dp,
    onDrag: () -> Unit = {},
): Unit = PanelSplitter(
    onDrag = { growth ->
        onDrag()
        state.onDrag(growth, availableHeight)
    },
    onDragStopped = state::onDragStopped,
    onReset = state::onReset,
    side = state.panel.side,
)
