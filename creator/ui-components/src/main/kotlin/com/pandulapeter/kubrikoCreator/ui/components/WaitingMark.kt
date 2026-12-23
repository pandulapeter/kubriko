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

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.foundation.FieldEdits
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * Whether what [edits] asked for has been waiting for so long that its field shouldn't look as if it was made.
 */
@Composable
public fun rememberIsWaitingLong(edits: FieldEdits): Boolean {
    var isWaitingLong by remember(edits) { mutableStateOf(false) }
    LaunchedEffect(edits) {
        edits.waits.collectLatest { isWaiting ->
            if (isWaiting) delay(LONG_WAIT_IN_MILLISECONDS)
            isWaitingLong = isWaiting
        }
    }
    return isWaitingLong
}

/**
 * Draws a small dot in the room a field leaves at its end, beside its first line, while [isWaiting].
 */
@Composable
internal fun Modifier.waitingMark(isWaiting: Boolean): Modifier {
    val alpha by animateFloatAsState(if (isWaiting) 1f else 0f, CreatorMotion.short())
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    return drawBehind {
        if (alpha > 0f) drawCircle(color, radius = MARK_RADIUS.toPx(), center = Offset(size.width - MARK_INSET.toPx(), FIELD_HEIGHT.toPx() / 2), alpha = alpha)
    }
}

private val MARK_RADIUS = 2.dp

private val MARK_INSET = 7.dp

private const val LONG_WAIT_IN_MILLISECONDS = 500L
