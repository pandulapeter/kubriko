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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup

/**
 * Shows [label], and after it the [shortcut] that does the same, if any, in a tooltip under the pointer while it rests on
 * [content], and under [content] once Tab has gone to it; nothing for no label.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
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
            Popup(
                popupPositionProvider = rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
            ) {
                TooltipFace(label, shortcut)
            }
        }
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
