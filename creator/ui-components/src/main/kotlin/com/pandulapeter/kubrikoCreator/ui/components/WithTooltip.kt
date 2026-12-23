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

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipDefaults.rememberTooltipPositionProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider

/**
 * Shows [label], and after it the [shortcut] that does the same, if any, in a tooltip under the pointer while it rests on
 * [content], and under [content] once Tab has gone to it, until the pointer or another key is used; nothing for no label. A
 * [label] that comes and goes is passed as null rather than leaving this out, which would take the focus from [content].
 */
@OptIn(ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
public fun WithTooltip(
    label: String?,
    modifier: Modifier = Modifier,
    shortcut: String? = null,
    content: @Composable () -> Unit,
) {
    var isReachedByTab by remember { mutableStateOf(false) }
    TooltipArea(
        modifier = modifier
            .onFocusChanged { if (!it.hasFocus) isReachedByTab = false }
            .onPointerEvent(PointerEventType.Enter) { isReachedByTab = false }
            .onPreviewKeyEvent { event ->
                // Tab is pressed on what has the focus before and let go on what has it after.
                when (event.type) {
                    KeyEventType.KeyUp -> if (event.key == Key.Tab) isReachedByTab = true
                    KeyEventType.KeyDown -> isReachedByTab = false
                }
                false
            },
        tooltip = { label?.let { TooltipFace(it, shortcut) } },
        delayMillis = 500,
        tooltipPlacement = TooltipPlacement.CursorPoint(offset = DpOffset(0.dp, 16.dp)),
    ) {
        content()
        if (isReachedByTab && label != null) {
            val below = rememberTooltipPositionProvider(TooltipAnchorPosition.Below)
            val position = remember(below) { UntouchablePosition(below) }
            Popup(
                popupPositionProvider = position,
                onDismissRequest = { isReachedByTab = false },
            ) {
                Box(position.modifier) { TooltipFace(label, shortcut) }
            }
        }
    }
}

/**
 * Puts a popup where [position] does, while the popup itself has no size, so that it covers nothing: a popup takes every
 * click and scroll over it, and one shown for the keyboard may be over what the mouse is after.
 */
private class UntouchablePosition(
    private val position: PopupPositionProvider,
) : PopupPositionProvider {
    private var contentSize = IntSize.Zero

    /**
     * What the popup's content has to be in.
     */
    val modifier = Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        contentSize = IntSize(placeable.width, placeable.height)
        layout(0, 0) { placeable.place(0, 0) }
    }

    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val offset = position.calculatePosition(anchorBounds, windowSize, layoutDirection, contentSize)
        return IntOffset(
            x = offset.x.coerceIn(0, (windowSize.width - contentSize.width).coerceAtLeast(0)),
            y = offset.y.coerceIn(0, (windowSize.height - contentSize.height).coerceAtLeast(0)),
        )
    }
}

@Composable
private fun TooltipFace(
    label: String,
    shortcut: String?,
) = Surface(
    color = MaterialTheme.colorScheme.inverseSurface,
    shape = MaterialTheme.shapes.small,
) {
    Row(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            modifier = Modifier.weight(1f, fill = false),
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.inverseOnSurface,
        )
        if (shortcut != null) {
            Text(
                text = shortcut,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f),
                maxLines = 1,
            )
        }
    }
}
