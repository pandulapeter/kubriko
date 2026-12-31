/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.manager

import com.pandulapeter.kubriko.actor.traits.Overlay
import kotlinx.collections.immutable.ImmutableList
import kotlin.concurrent.Volatile

/**
 * The overlays grouped by layer and sorted by drawing order, rebuilt only when the list or any overlay's order or layer
 * changed. Refreshed on the tick thread.
 */
internal class OverlayLayers {
    private val drawingOrderComparator = Comparator<Overlay> { a, b ->
        (b.overlayDrawingOrder + 0f).compareTo(a.overlayDrawingOrder + 0f)
    }
    private val mirror = ListMirror<Overlay>()
    private var lastOverlays: ImmutableList<Overlay>? = null
    private var drawingOrders = FloatArray(0)
    private var layerIndices = LongArray(0)

    /** Never mutated once published, so the render thread can read it while the next one is built. */
    @Volatile
    var sortedByLayer: Map<Int?, List<Overlay>> = emptyMap()
        private set

    fun refresh(overlays: ImmutableList<Overlay>) {
        val actors = mirror.of(overlays)
        if (overlays === lastOverlays && isUpToDate(actors)) return
        lastOverlays = overlays
        if (drawingOrders.size < actors.size) {
            drawingOrders = FloatArray(actors.size)
            layerIndices = LongArray(actors.size)
        }
        val grouped = HashMap<Int?, ArrayList<Overlay>>()
        for (i in actors.indices) {
            val overlay = actors[i]
            drawingOrders[i] = overlay.overlayDrawingOrder
            layerIndices[i] = overlay.layerIndex.encodeLayerIndex()
            grouped.getOrPut(overlay.layerIndex) { ArrayList() }.add(overlay)
        }
        for (layer in grouped.values) layer.sortWith(drawingOrderComparator)
        sortedByLayer = grouped
    }

    private fun isUpToDate(actors: ArrayList<Overlay>): Boolean {
        for (i in actors.indices) {
            val overlay = actors[i]
            if (!drawingOrders[i].isSameDrawingOrderAs(overlay.overlayDrawingOrder) ||
                layerIndices[i] != overlay.layerIndex.encodeLayerIndex()
            ) return false
        }
        return true
    }
}

/** Whether two drawing orders sort alike, as the comparators see them: -0 like 0, and NaN like itself. */
internal fun Float.isSameDrawingOrderAs(other: Float) = (this + 0f).compareTo(other + 0f) == 0

/** A layer index as a primitive to compare with; `Long.MIN_VALUE`, which no `Int` maps to, stands for null. */
internal fun Int?.encodeLayerIndex() = this?.toLong() ?: Long.MIN_VALUE
