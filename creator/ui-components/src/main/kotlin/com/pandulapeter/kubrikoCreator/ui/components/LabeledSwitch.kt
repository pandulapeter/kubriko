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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset

/**
 * A switch with its [label] before it, toggled by a click on either, which also names it for accessibility.
 *
 * @param enabled Whether it can be toggled; a disabled one still shows its state.
 * @param contentPadding The room around the label and the switch inside the area that toggles it and shows its hover and
 * press feedback. Without one, that area is rounded and reaches a little past both sides, so the label stays lined up with
 * what is above and under it.
 */
@Composable
public fun LabeledSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    labelStyle: TextStyle = MaterialTheme.typography.bodySmall,
    enabled: Boolean = true,
    contentPadding: PaddingValues? = null,
): Unit = Row(
    modifier = modifier
        .then(if (contentPadding == null) Modifier.overhanging() else Modifier)
        .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
        .padding(contentPadding ?: PaddingValues(horizontal = OVERHANG)),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
        text = label,
        style = labelStyle,
    )
    Switch(
        checked = checked,
        onCheckedChange = null,
        enabled = enabled,
    )
}

/**
 * Reaches [OVERHANG] past both sides of the place its parent gives it, in a rounded shape.
 */
private fun Modifier.overhanging() = layout { measurable, constraints ->
    val overhang = OVERHANG.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = overhang * 2))
    layout((placeable.width - overhang * 2).coerceAtLeast(constraints.minWidth), placeable.height) {
        placeable.place(-overhang, 0)
    }
}.clip(RoundedCornerShape(6.dp))

private val OVERHANG = 4.dp
