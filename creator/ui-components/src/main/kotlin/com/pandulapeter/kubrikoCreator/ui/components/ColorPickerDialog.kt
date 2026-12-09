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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.foundation.ColorHex
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.Res
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.action_cancel
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.action_done
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.color_picker_brightness
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.color_picker_hex
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.color_picker_hue
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.color_picker_opacity
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.color_picker_saturation
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.color_picker_title
import org.jetbrains.compose.resources.stringResource

/**
 * Picks a color by its hue, saturation, brightness, and opacity, or by its hex code. Nothing changes until it is
 * confirmed.
 *
 * @param initialColor As `0xAARRGGBB`.
 * @param onColorSelected Called with the picked color, as `0xAARRGGBB`.
 * @param isAlphaEnabled Whether the color may be translucent.
 * @param palette Colors offered as swatches above the sliders, each `0xAARRGGBB`; a click on one takes it.
 */
@Composable
public fun ColorPickerDialog(
    initialColor: Long,
    onColorSelected: (Long) -> Unit,
    onDismiss: () -> Unit,
    isAlphaEnabled: Boolean = true,
    palette: List<Long> = emptyList(),
) {
    var value by remember { mutableStateOf(ColorPickerValue.of(initialColor, isAlphaEnabled)) }
    val hsv = value.color
    CreatorDialog(
        title = stringResource(Res.string.color_picker_title),
        maxWidth = 420.dp,
        onDismiss = onDismiss,
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .clip(MaterialTheme.shapes.small)
                        .checkerboard()
                        .background(Color(value.argb))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small),
                )
                if (palette.isNotEmpty()) {
                    PaletteSwatches(palette = palette, onPicked = { value = ColorPickerValue.of(it, isAlphaEnabled) })
                }
                CompactTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = value.text,
                    onValueChange = { value = value.withText(it) },
                    label = stringResource(Res.string.color_picker_hex),
                    isError = !value.isTextValid,
                )
                GradientSlider(
                    label = stringResource(Res.string.color_picker_hue),
                    value = hsv.hue / 360f,
                    gradient = Brush.horizontalGradient(HUES.map { Color.hsv(it, 1f, 1f) }),
                    onValueChange = { value = value.withColor(hsv.copy(hue = it * 360f)) },
                )
                GradientSlider(
                    label = stringResource(Res.string.color_picker_saturation),
                    value = hsv.saturation,
                    gradient = Brush.horizontalGradient(listOf(Color.hsv(hsv.hue, 0f, hsv.brightness), Color.hsv(hsv.hue, 1f, hsv.brightness))),
                    onValueChange = { value = value.withColor(hsv.copy(saturation = it)) },
                )
                GradientSlider(
                    label = stringResource(Res.string.color_picker_brightness),
                    value = hsv.brightness,
                    gradient = Brush.horizontalGradient(listOf(Color.Black, Color.hsv(hsv.hue, hsv.saturation, 1f))),
                    onValueChange = { value = value.withColor(hsv.copy(brightness = it)) },
                )
                if (isAlphaEnabled) {
                    GradientSlider(
                        label = stringResource(Res.string.color_picker_opacity),
                        value = hsv.alpha,
                        gradient = Brush.horizontalGradient(listOf(Color.hsv(hsv.hue, hsv.saturation, hsv.brightness, 0f), Color.hsv(hsv.hue, hsv.saturation, hsv.brightness))),
                        onValueChange = { value = value.withColor(hsv.copy(alpha = it)) },
                        isOverCheckerboard = true,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        },
        confirmButton = {
            Button(onClick = { onColorSelected(value.argb) }) { Text(stringResource(Res.string.action_done)) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaletteSwatches(
    palette: List<Long>,
    onPicked: (Long) -> Unit,
) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    palette.forEach { color ->
        val hex = ColorHex.format(color)
        WithTooltip(hex) {
            Box(
                Modifier
                    .size(20.dp)
                    .clip(MaterialTheme.shapes.extraSmall)
                    .checkerboard(4.dp)
                    .background(Color(color))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraSmall)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(role = Role.Button) { onPicked(color) }
                    .semantics { contentDescription = hex },
            )
        }
    }
}

private val HUES = listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f)
