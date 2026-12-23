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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * How a Block's row shows the selection it may be in: [isSelected], among those the keys act on now ([isListFocused]) or
 * not, and as the one the keys are at ([isAtKeys]).
 */
internal data class BlockRowSelection(
    val isSelected: Boolean = false,
    val isListFocused: Boolean = false,
    val isAtKeys: Boolean = false,
)

/**
 * Shows [selection] on a Block's card: outlined in the brand color while the keys act on it and quietly while something
 * else holds the focus, and more strongly where the keys are.
 */
@Composable
internal fun Modifier.selectedAs(selection: BlockRowSelection): Modifier {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    val outline = if (selection.isSelected && selection.isListFocused) colors.primary else colors.outline
    return semantics {
        selected = selection.isSelected
        if (selection.isAtKeys) focused = true
    }
        .then(if (selection.isSelected) Modifier.background(colors.primary.copy(alpha = SELECTED_ALPHA)) else Modifier)
        .then(if (selection.isSelected || selection.isAtKeys) Modifier.border(if (selection.isAtKeys) 2.dp else 1.dp, outline, shape) else Modifier)
}

/**
 * Calls [onClick] for a click on this row that nothing in it takes, such as a field, a button, or the start of a drag, with
 * whether Shift was held.
 */
@Composable
internal fun Modifier.clickedAround(onClick: (isShiftPressed: Boolean) -> Unit): Modifier {
    val currentOnClick by rememberUpdatedState(onClick)
    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown()
            val press = currentEvent
            if (press.buttons.isSecondaryPressed || press.buttons.isTertiaryPressed) return@awaitEachGesture
            waitForUpOrCancellation()?.let { up ->
                up.consume()
                currentOnClick(press.keyboardModifiers.isShiftPressed)
            }
        }
    }
}

private const val SELECTED_ALPHA = 0.08f
