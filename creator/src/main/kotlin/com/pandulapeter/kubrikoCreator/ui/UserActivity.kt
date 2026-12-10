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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput

/**
 * When the user last worked in the editor, so that following the AI doesn't pull the editor away mid-keystroke or
 * mid-drag. Used on the main thread.
 *
 * @param clock The current time in milliseconds.
 */
internal class UserActivity(
    private val clock: () -> Long = System::currentTimeMillis,
) {
    /**
     * When the user last pressed a key or a pointer button in the editor, or dragged in it, if they did since the last
     * [forget].
     */
    var lastInputAt: Long? by mutableStateOf(null)
        private set

    fun onInput() {
        lastInputAt = clock()
    }

    /**
     * Whether the user worked in the editor within the last [BUSY_IN_MILLISECONDS].
     */
    fun isBusy() = remainingBusyInMillis() > 0

    /**
     * How long the user stays [isBusy] without another input.
     */
    fun remainingBusyInMillis(): Long = lastInputAt?.let { (it + BUSY_IN_MILLISECONDS - clock()).coerceAtLeast(0) } ?: 0

    /**
     * Counts the user as idle from now, until their next input.
     */
    fun forget() {
        lastInputAt = null
    }

    companion object {
        const val BUSY_IN_MILLISECONDS = 3_000L
    }
}

/**
 * Reports every key and pointer press, and every drag, inside this element to [onInput] before what is inside sees it,
 * consuming nothing.
 */
internal fun Modifier.reportingUserInput(onInput: () -> Unit) = onPreviewKeyEvent { event ->
    if (event.type == KeyEventType.KeyDown) onInput()
    false
}.pointerInput(onInput) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Press || (event.type == PointerEventType.Move && event.changes.any { it.pressed })) onInput()
        }
    }
}
