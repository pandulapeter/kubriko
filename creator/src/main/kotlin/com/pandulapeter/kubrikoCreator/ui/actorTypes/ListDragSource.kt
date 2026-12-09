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

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot

/**
 * Lets the element be dragged as [item] into a list, reporting the pointer to [state] in root coordinates. In a lazy list,
 * the element's item stays composed while it is dragged, so that the drag outlives the list scrolling it out of view.
 */
@Composable
internal fun <T : Any> Modifier.listDragSource(state: ListDragState<T>, item: () -> T): Modifier {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val currentItem by rememberUpdatedState(item)
    val pin = rememberDragPin()
    return onGloballyPositioned { origin = it.positionInRoot() }.pointerInput(state) {
        detectDragGestures(
            onDragStart = {
                pin.hold()
                state.start(currentItem(), origin + it)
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

/**
 * Pins the lazy list item it is remembered in (if any) while held, released at the latest when it leaves composition.
 */
@Composable
private fun rememberDragPin(): DragPin {
    val container = LocalPinnableContainer.current
    val pin = remember(container) { DragPin(container) }
    DisposableEffect(pin) { onDispose(pin::release) }
    return pin
}

private class DragPin(private val container: PinnableContainer?) {
    private var handle: PinnableContainer.PinnedHandle? = null

    fun hold() {
        if (handle == null) handle = container?.pin()
    }

    fun release() {
        handle?.release()
        handle = null
    }
}

/**
 * The key of the row last dragged from [draggedIndex] (while it is dragged, and after it is dropped, until the next
 * drag), so that the list draws it above the others while it moves to its new place.
 */
@Composable
internal fun rememberDraggedKey(draggedIndex: Int?, keys: List<Long>): Long? = rememberLastDraggedKey(draggedIndex?.let(keys::getOrNull))

/**
 * The last [draggedKey] that wasn't null (while its row is dragged, and after it is dropped, until the next drag), so that
 * the list draws that row above the others while it moves to its new place.
 */
@Composable
internal fun rememberLastDraggedKey(draggedKey: Long?): Long? {
    var lastDraggedKey by remember { mutableStateOf<Long?>(null) }
    SideEffect { draggedKey?.let { lastDraggedKey = it } }
    return lastDraggedKey
}
