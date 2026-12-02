/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.uiComponents

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.text.TextRange
import kotlinx.coroutines.flow.collectLatest

/**
 * Remembers a [TextFieldState] that behaves like a text field controlled by a value: it shows [value], reports every
 * edit through [onValueChange], and puts [value] back when the caller doesn't take an edit up within a frame. A [value]
 * changed elsewhere replaces the text, keeping the selection where the new text still has room for it.
 *
 * @param value The text to show.
 * @param onValueChange Called with the text after each edit made in the field.
 * @return The state to pass to a `BasicTextField`.
 */
@Composable
fun rememberSyncedTextFieldState(
    value: String,
    onValueChange: (String) -> Unit,
): TextFieldState {
    val state = remember { TextFieldState(value, TextRange(value.length)) }
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collectLatest { text ->
            if (text != currentValue) {
                currentOnValueChange(text)
                // The caller's new value is composed in the frame after the edit, so its answer is known after two.
                withFrameNanos { }
                withFrameNanos { }
                if (currentValue != text && state.text.toString() == text) {
                    state.replaceKeepingSelection(currentValue)
                }
            }
        }
    }
    LaunchedEffect(value) {
        if (state.text.toString() != value) {
            state.replaceKeepingSelection(value)
        }
    }
    return state
}

private fun TextFieldState.replaceKeepingSelection(text: String) = edit {
    val previousSelection = selection
    replace(0, length, text)
    selection = TextRange(previousSelection.start.coerceAtMost(text.length), previousSelection.end.coerceAtMost(text.length))
}
