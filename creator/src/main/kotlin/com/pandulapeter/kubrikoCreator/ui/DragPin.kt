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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer

/**
 * Pins the lazy list item it is remembered in (if any) while held, so that a drag begun in it outlives the list scrolling
 * it out of view. A drag whose element goes all the same (deleted, or renamed, by the AI say) can't count on an end from
 * its gesture, so [onLost] is called then.
 */
@Composable
internal fun rememberDragPin(onLost: () -> Unit): DragPin {
    val container = LocalPinnableContainer.current
    val currentOnLost by rememberUpdatedState(onLost)
    val pin = remember(container) { DragPin(container) }
    DisposableEffect(pin) {
        onDispose {
            if (pin.isHeld) {
                pin.release()
                currentOnLost()
            }
        }
    }
    return pin
}

internal class DragPin(private val container: PinnableContainer?) {
    private var handle: PinnableContainer.PinnedHandle? = null
    var isHeld = false
        private set

    fun hold() {
        if (isHeld) return
        isHeld = true
        handle = container?.pin()
    }

    fun release() {
        isHeld = false
        handle?.release()
        handle = null
    }
}
