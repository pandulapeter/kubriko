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

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.pandulapeter.kubrikoCreator.ui.ScrollingAtEdges

/**
 * Makes the lazy list of [listState] where items dragged with [state] are dropped: its [rowCount] items after the first
 * [itemsAbove], of [rowContentType], are the rows the gaps are between. It scrolls while an item is held near its top or
 * bottom edge, up no further than the first row, since nothing can be dropped above it.
 */
@Composable
internal fun Modifier.lazyListDropTarget(
    state: ListDragState<*>,
    listState: LazyListState,
    rowCount: Int,
    rowContentType: Any,
    itemsAbove: Int = 0,
): Modifier {
    var listTop by remember { mutableFloatStateOf(0f) }
    state.laidOutRows = { laidOutRows(listState.layoutInfo.visibleItemsInfo, listTop - listState.layoutInfo.viewportStartOffset, rowCount, rowContentType, itemsAbove) }
    ScrollingAtEdges(listState, isDragging = state.dragged != null) { edge, maximumStep ->
        upToFirstRow(state.autoScrollStep(edge, maximumStep), state.laidOutRows(), listTop)
    }
    return onGloballyPositioned { coordinates ->
        state.listBounds = coordinates.boundsInRoot()
        listTop = coordinates.positionInRoot().y
    }
}

/**
 * The rows among [items] (those of [rowContentType], the [rowCount] items of the list after the first [itemsAbove]),
 * with their spans in root coordinates for a list whose items start at [itemsTop]. With none of them laid out, the gap is
 * after the last row if the list shows what comes after the rows.
 */
internal fun laidOutRows(items: List<LazyListItemInfo>, itemsTop: Float, rowCount: Int, rowContentType: Any, itemsAbove: Int = 0): LaidOutRows {
    val rows = items.filter { it.contentType == rowContentType }
    return LaidOutRows(
        firstIndex = rows.firstOrNull()?.let { it.index - itemsAbove } ?: if (items.any { it.index >= itemsAbove + rowCount }) rowCount else 0,
        spans = rows.map { (itemsTop + it.offset)..(itemsTop + it.offset + it.size) },
    )
}

/**
 * [step] unless it scrolls up although the first of [rows] is already in view, or further down, in a list whose view
 * starts at [top].
 */
internal fun upToFirstRow(step: Float, rows: LaidOutRows, top: Float) =
    if (step < 0f && rows.firstIndex == 0 && (rows.spans.firstOrNull()?.start ?: top) >= top) 0f else step
