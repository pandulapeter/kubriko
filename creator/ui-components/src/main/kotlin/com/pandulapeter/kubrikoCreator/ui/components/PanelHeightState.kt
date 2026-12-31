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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.PanelWidths.Panel

/**
 * The height of a [PanelSide.BOTTOM] [panel] as its splitter is dragged, kept in the [PanelLayout] once the drag ends. The panel leaves
 * the editor above it the room its lists need, unless the user drags it over that: then as much as they left it, for as long as the
 * panel is remembered.
 */
@Stable
public class PanelHeightState internal constructor(
    public val panel: Panel,
    private var layout: PanelLayout,
) {
    private var keptHeight by mutableStateOf(layout.sizeOf(panel))
    private var dragged by mutableStateOf<DraggedHeight?>(null)

    /**
     * How tall the panel was drawn when the drag going on started, or null when none is.
     */
    private var heightBeforeDrag: Dp? = null

    /**
     * The height to draw the panel at in a column [availableHeight] tall, within the limits of [clampedPanelHeight].
     */
    public fun heightIn(availableHeight: Dp): Dp = dragged?.let { clampedPanelHeight(it.height, availableHeight, it.heightAbove) } ?: clampedPanelHeight(keptHeight, availableHeight)

    /**
     * Follows a drag of the splitter that grows the panel by [growthInDp] in a column [availableHeight] tall.
     */
    public fun onDrag(growthInDp: Float, availableHeight: Dp) {
        val shown = heightIn(availableHeight)
        if (heightBeforeDrag == null) heightBeforeDrag = shown
        val height = clampedPanelHeight(shown + growthInDp.dp, availableHeight, heightAbove = 0.dp)
        dragged = DraggedHeight(height, heightAbove = availableHeight - height, isLargest = height == clampedPanelHeight(Dp.Infinity, availableHeight, heightAbove = 0.dp))
    }

    /**
     * Keeps the dragged height in the layout once the drag ends, unless a window too low for the height kept before made it: the one
     * the panel had already, or the largest there is room for.
     */
    public fun onDragStopped() {
        val before = heightBeforeDrag ?: return
        heightBeforeDrag = null
        val dragged = dragged ?: return
        if (dragged.height != before && !(dragged.isLargest && dragged.height < keptHeight)) layout.onSizeChange(panel, dragged.height)
    }

    /**
     * Gives the panel its default height again.
     */
    public fun onReset() {
        dragged = null
        layout.onSizeReset(panel)
    }

    /**
     * Follows the [newLayout], in which the panel may have been given another height than the one dragged to here.
     */
    internal fun onLayout(newLayout: PanelLayout) {
        val height = newLayout.sizeOf(panel)
        if (heightBeforeDrag == null && height != keptHeight && height != dragged?.height) dragged = null
        keptHeight = height
        layout = newLayout
    }

    /**
     * @param heightAbove How much of the column the user left to what is above the panel.
     * @param isLargest Whether the column has no room for more.
     */
    private class DraggedHeight(val height: Dp, val heightAbove: Dp, val isLargest: Boolean)
}

/**
 * Remembers the [PanelHeightState] of [panel] in [layout].
 */
@Composable
public fun rememberPanelHeight(panel: Panel, layout: PanelLayout): PanelHeightState {
    val state = remember(panel) { PanelHeightState(panel, layout) }
    state.onLayout(layout)
    return state
}
