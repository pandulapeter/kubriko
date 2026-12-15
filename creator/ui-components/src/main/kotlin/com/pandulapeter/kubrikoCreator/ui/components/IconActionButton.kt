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

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A compact icon-only button, named by a tooltip (with the [shortcut] doing the same, if any) and for screen readers by
 * the same [label]. [isSmall] makes it fit
 * inside a one-line field, and [isFocusable] false keeps the focus where it is when it is clicked, as for a field's own
 * button.
 */
@Composable
public fun IconActionButton(
    icon: DrawableResource,
    label: StringResource,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    isSmall: Boolean = false,
    isFocusable: Boolean = true,
    tint: Color = LocalContentColor.current,
    shortcut: String? = null,
): Unit = IconActionButton(
    icon = icon,
    label = stringResource(label),
    onClick = onClick,
    modifier = modifier,
    isEnabled = isEnabled,
    isSmall = isSmall,
    isFocusable = isFocusable,
    tint = tint,
    shortcut = shortcut,
)

/**
 * An [IconActionButton] whose [label] is put together at the call site.
 */
@Composable
public fun IconActionButton(
    icon: DrawableResource,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    isSmall: Boolean = false,
    isFocusable: Boolean = true,
    tint: Color = LocalContentColor.current,
    shortcut: String? = null,
): Unit = WithTooltip(
    label = label,
    modifier = modifier,
    shortcut = shortcut,
) {
    IconButton(
        modifier = Modifier
            .size(if (isSmall) 20.dp else 36.dp)
            .then(if (isFocusable) Modifier else Modifier.focusProperties { canFocus = false }),
        enabled = isEnabled,
        onClick = onClick,
    ) {
        Icon(
            modifier = Modifier.size(if (isSmall) 16.dp else 20.dp),
            painter = painterResource(icon),
            contentDescription = label,
            tint = if (isEnabled) tint else tint.copy(alpha = 0.38f),
        )
    }
}
