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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.foundation.ColorHex
import com.pandulapeter.kubrikoCreator.ui.theme.fieldBorder
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.Res
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.actor_type_color
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.color_picker_title
import org.jetbrains.compose.resources.stringResource

/**
 * A hex code field (`#RRGGBB`, or `#AARRGGBB` for a translucent color) with a swatch of the current color, which
 * opens the color picker.
 *
 * @param color The color, or null for none to show (several things with different ones), which leaves the field and its
 *   swatch empty.
 * @param placeholder What an empty field shows.
 * @param isAlphaEnabled False for a field that takes only opaque colors: its picker has no opacity, it marks an
 *   `#AARRGGBB` code as an error rather than taking it, and it shows a translucent [color] as opaque.
 * @param label What the field is labeled with, or null for "Color".
 */
@Composable
public fun ColorField(
    color: Long?,
    onColorChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    isAlphaEnabled: Boolean = true,
    label: String? = null,
    placeholder: String? = null,
): Unit = Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val shownColor = if (color == null || isAlphaEnabled) color else ColorHex.opaque(color)
    fun parse(text: String) = ColorHex.parse(text)?.takeIf { isAlphaEnabled || ColorHex.isOpaque(it) }
    val draft = rememberFieldDraft(
        value = shownColor,
        format = { it?.let(ColorHex::format).orEmpty() },
        shows = { text, shown -> if (shown == null) text.isEmpty() else parse(text) == shown },
    )
    var isPickerOpen by remember { mutableStateOf(false) }
    val pickerTitle = stringResource(Res.string.color_picker_title)
    WithTooltip(
        label = pickerTitle,
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .checkerboard()
                .background(shownColor?.let(::Color) ?: Color.Transparent)
                .border(1.dp, MaterialTheme.colorScheme.fieldBorder(), CircleShape)
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(role = Role.Button) { isPickerOpen = true }
                .semantics { contentDescription = pickerTitle },
        )
    }
    if (isPickerOpen) {
        ColorPickerDialog(
            initialColor = shownColor ?: OPAQUE_WHITE,
            isAlphaEnabled = isAlphaEnabled,
            onColorSelected = {
                isPickerOpen = false
                draft.change(ColorHex.format(it), it, onColorChange)
            },
            onDismiss = { isPickerOpen = false },
        )
    }
    val isError = parse(draft.text) == null && !(shownColor == null && draft.text.isEmpty())
    CompactTextField(
        modifier = Modifier.draftField(draft, holdsDraft = isError),
        value = draft.text,
        onValueChange = { newText -> draft.change(newText, parse(newText), onColorChange) },
        label = label ?: stringResource(Res.string.actor_type_color),
        placeholder = placeholder,
        isError = isError,
        textWidth = COLOR_CODE_WIDTH,
        isWaiting = rememberIsWaitingLong(draft.edits),
    )
}

/**
 * How wide a [ColorField]'s code is: room for `#AARRGGBB`, whatever its label.
 */
private val COLOR_CODE_WIDTH = 84.dp

/**
 * What the picker of a field without a color starts from.
 */
private const val OPAQUE_WHITE = 0xFFFFFFFF
