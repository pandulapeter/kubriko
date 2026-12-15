/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.DIALOG_PAGE_GUTTER
import com.pandulapeter.kubrikoCreator.ui.components.fullBleed

/**
 * One setting on a page of a settings dialog: its [label], with an optional [description] under it, on the left, and its
 * [control] on the right, or under them where it is too wide to leave the label a line of its own. The row reaches the
 * page's edges, so a [modifier] that makes it clickable gives feedback across the whole pane, as [SettingsSwitch] does.
 */
@Composable
internal fun SettingsRow(
    label: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    descriptionColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    control: @Composable () -> Unit,
) = Layout(
    modifier = Modifier
        .fullBleed(DIALOG_PAGE_GUTTER)
        .fillMaxWidth()
        .then(modifier)
        .padding(horizontal = DIALOG_PAGE_GUTTER, vertical = 8.dp),
    content = {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
        )
        Column {
            if (description != null) {
                Text(
                    modifier = Modifier.padding(top = 2.dp),
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = descriptionColor,
                )
            }
        }
        Box { control() }
    },
) { (labelText, descriptionText, controlBox), constraints ->
    val width = constraints.maxWidth
    val controlPlaceable = controlBox.measure(Constraints(maxWidth = width))
    val widthBesideControl = width - controlPlaceable.width - CONTROL_GAP.roundToPx()
    val isBeside = labelText.maxIntrinsicWidth(Constraints.Infinity) <= widthBesideControl
    val textConstraints = Constraints(maxWidth = if (isBeside) widthBesideControl else width)
    val labelPlaceable = labelText.measure(textConstraints)
    val descriptionPlaceable = descriptionText.measure(textConstraints)
    val textHeight = labelPlaceable.height + descriptionPlaceable.height
    val controlTop = textHeight + CONTROL_TOP_GAP.roundToPx()
    val height = if (isBeside) maxOf(textHeight, controlPlaceable.height) else controlTop + controlPlaceable.height
    layout(width, height) {
        val textTop = if (isBeside) (height - textHeight) / 2 else 0
        labelPlaceable.placeRelative(0, textTop)
        descriptionPlaceable.placeRelative(0, textTop + labelPlaceable.height)
        if (isBeside) {
            controlPlaceable.placeRelative(width - controlPlaceable.width, (height - controlPlaceable.height) / 2)
        } else {
            controlPlaceable.placeRelative(0, controlTop)
        }
    }
}

private val CONTROL_GAP = 24.dp
private val CONTROL_TOP_GAP = 8.dp
