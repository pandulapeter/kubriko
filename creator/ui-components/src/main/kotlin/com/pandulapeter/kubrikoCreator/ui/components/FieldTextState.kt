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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.text.TextRange
import com.pandulapeter.kubrikoCreator.foundation.FieldEdits
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first

/**
 * Remembers a [TextFieldState] that shows [value] and reports every edit through [onValueChange]. It puts [value] back when the
 * caller doesn't take an edit up, but only once it is known what came of the change the edit asked for, and never while an input
 * method is still composing a word ([isComposing]), which replacing the text would end. What is typed is asked for as [edits].
 */
@Composable
internal fun rememberFieldTextState(
    value: String,
    onValueChange: (String) -> Unit,
    edits: FieldEdits = remember { FieldEdits() },
    isComposing: (TextFieldState) -> Boolean = { it.composition != null },
): TextFieldState {
    val state = remember { TextFieldState(value, TextRange(value.length)) }
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    suspend fun showValue() {
        snapshotFlow { isComposing(state) }.first { !it }
        if (!edits.isWaiting && state.text.toString() != currentValue) state.replaceKeepingSelection(currentValue)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collectLatest { text ->
            if (text != currentValue || edits.isWaiting) {
                edits.asking { TypedEdits.typing(text, field = state) { currentOnValueChange(text) } }
                awaitNewValue()
                showValue()
            }
        }
    }
    LaunchedEffect(edits) {
        edits.collectOutcomes {
            awaitNewValue()
            showValue()
        }
    }
    LaunchedEffect(value) { showValue() }
    return state
}

/**
 * Waits until the value an edit just made leaves is composed, which it is in the frame after it.
 */
internal suspend fun awaitNewValue() = repeat(2) { withFrameNanos { } }

private fun TextFieldState.replaceKeepingSelection(text: String) = edit {
    val previousSelection = selection
    replace(0, length, text)
    selection = TextRange(previousSelection.start.coerceAtMost(text.length), previousSelection.end.coerceAtMost(text.length))
}
