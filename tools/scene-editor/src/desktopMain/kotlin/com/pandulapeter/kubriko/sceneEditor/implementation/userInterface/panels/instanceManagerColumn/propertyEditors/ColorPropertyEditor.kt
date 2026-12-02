/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.sceneEditor.implementation.userInterface.panels.instanceManagerColumn.propertyEditors

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.placeCursorAtEnd
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubriko.helpers.extensions.toHSV
import com.pandulapeter.kubriko.sceneEditor.implementation.userInterface.LocalTextInputFocusReporter
import com.pandulapeter.kubriko.sceneEditor.implementation.userInterface.components.EditorText
import com.pandulapeter.kubriko.sceneEditor.implementation.userInterface.panels.settings.ColorEditorMode
import kubriko.tools.scene_editor.generated.resources.Res
import kubriko.tools.scene_editor.generated.resources.property_alpha
import kubriko.tools.scene_editor.generated.resources.property_blue
import kubriko.tools.scene_editor.generated.resources.property_green
import kubriko.tools.scene_editor.generated.resources.property_hex_prefix
import kubriko.tools.scene_editor.generated.resources.property_hue
import kubriko.tools.scene_editor.generated.resources.property_red
import kubriko.tools.scene_editor.generated.resources.property_saturation
import kubriko.tools.scene_editor.generated.resources.property_value
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ColorPropertyEditor(
    name: String,
    value: Color,
    onValueChanged: (Color) -> Unit,
    colorEditorMode: ColorEditorMode,
) = Column(
    modifier = Modifier.fillMaxWidth(),
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EditorText(
            text = name,
            isBold = true,
        )
        Row {
            EditorText(
                text = stringResource(Res.string.property_hex_prefix),
            )
            HexInput(
                modifier = Modifier.weight(1f),
                value = value,
                onValueChanged = onValueChanged,
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(40.dp)
                .padding(end = 8.dp)
                .background(color = value),
        )
        FloatPropertyEditor(
            modifier = Modifier.weight(2f),
            name = stringResource(Res.string.property_alpha),
            value = value.alpha,
            onValueChanged = { onValueChanged(value.copy(alpha = it)) },
            valueRange = 0f..1f,
        )
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
    ) {
        when (colorEditorMode) {
            ColorEditorMode.HSV -> ControlsHSV(
                value = value,
                onValueChanged = onValueChanged,
            )

            ColorEditorMode.RGB -> ControlsRGB(
                value = value,
                onValueChanged = onValueChanged,
            )
        }
    }
}

@Composable
private fun HexInput(
    modifier: Modifier,
    value: Color,
    onValueChanged: (Color) -> Unit,
) {
    val hexText = value.toHexString()
    val state = remember { TextFieldState(hexText, TextRange(hexText.length)) }
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChanged by rememberUpdatedState(onValueChanged)
    var isFocused by remember { mutableStateOf(false) }
    val focusReporter = LocalTextInputFocusReporter.current
    DisposableEffect(Unit) {
        onDispose { if (isFocused) focusReporter(false) }
    }
    LaunchedEffect(hexText) {
        if (state.text.toString() != hexText) state.setTextAndPlaceCursorAtEnd(hexText)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            if (text != currentValue.toHexString()) text.parseHexColor(currentValue.alpha)?.let(currentOnValueChanged)
        }
    }
    BasicTextField(
        modifier = modifier.onFocusChanged { focusState ->
            if (focusState.isFocused != isFocused) {
                isFocused = focusState.isFocused
                focusReporter(focusState.isFocused)
            }
        },
        state = state,
        inputTransformation = HexInputTransformation,
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
    )
}

private val HexInputTransformation = InputTransformation {
    val text = asCharSequence().toString()
    val sanitized = sanitizeHexInput(text)
    if (sanitized != text) {
        replace(0, length, sanitized)
        placeCursorAtEnd()
    }
}

@Composable
private fun ControlsHSV(
    value: Color,
    onValueChanged: (Color) -> Unit,
) {
    val (colorHue, colorSaturation, colorValue) = value.toHSV()
    FloatPropertyEditor(
        name = stringResource(Res.string.property_hue),
        value = colorHue,
        onValueChanged = { onValueChanged(Color.hsv(it, colorSaturation, colorValue).copy(alpha = value.alpha)) },
        valueRange = 0f..359.5f,
        enabled = colorSaturation > 0 && colorValue > 0,
        shouldUseHorizontalLayout = true,
    )
    FloatPropertyEditor(
        name = stringResource(Res.string.property_saturation),
        value = colorSaturation,
        onValueChanged = { onValueChanged(Color.hsv(colorHue, it, colorValue).copy(alpha = value.alpha)) },
        valueRange = 0f..1f,
        enabled = colorValue > 0,
        shouldUseHorizontalLayout = true,
    )
    FloatPropertyEditor(
        name = stringResource(Res.string.property_value),
        value = colorValue,
        onValueChanged = { onValueChanged(Color.hsv(colorHue, colorSaturation, it).copy(alpha = value.alpha)) },
        valueRange = 0f..1f,
        shouldUseHorizontalLayout = true,
    )
}

@Composable
private fun ControlsRGB(
    value: Color,
    onValueChanged: (Color) -> Unit,
) {
    FloatPropertyEditor(
        name = stringResource(Res.string.property_red),
        value = value.red,
        onValueChanged = { onValueChanged(value.copy(red = it)) },
        valueRange = 0f..1f,
        shouldUseHorizontalLayout = true,
    )
    FloatPropertyEditor(
        name = stringResource(Res.string.property_green),
        value = value.green,
        onValueChanged = { onValueChanged(value.copy(green = it)) },
        valueRange = 0f..1f,
        shouldUseHorizontalLayout = true,
    )
    FloatPropertyEditor(
        name = stringResource(Res.string.property_blue),
        value = value.blue,
        onValueChanged = { onValueChanged(value.copy(blue = it)) },
        valueRange = 0f..1f,
        shouldUseHorizontalLayout = true,
    )
}
