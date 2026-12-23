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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A field for a number that keeps whatever is being typed, and reports the value whenever it is a number the field takes;
 * a value changed elsewhere shows at once, while the field's own reports coming back late leave what is typed alone.
 *
 * @param value The number, or null for none to show (several things with different ones), which leaves the field empty.
 * @param placeholder What an empty field shows.
 * @param textWidth How wide the number is, for a field as wide as its label and that (see [CompactTextField]).
 * @param isValid Which numbers the field takes: one it doesn't is shown as an error, as text that is no number is, and
 *   isn't reported.
 * @param leading What stands before the field inside its outline.
 */
@Composable
public fun NumberField(
    label: StringResource,
    value: Float?,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    textWidth: Dp? = null,
    isValid: (Float) -> Boolean = { true },
    leading: (@Composable () -> Unit)? = null,
): Unit = NumberField(
    label = stringResource(label),
    value = value,
    onValueChange = onValueChange,
    modifier = modifier,
    placeholder = placeholder,
    textWidth = textWidth,
    isValid = isValid,
    leading = leading,
)

/**
 * A [NumberField] whose [label] is put together at the call site, or that has none, as one of a list of numbers.
 */
@Composable
public fun NumberField(
    label: String?,
    value: Float?,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    textWidth: Dp? = null,
    isValid: (Float) -> Boolean = { true },
    leading: (@Composable () -> Unit)? = null,
) {
    var text by remember { mutableStateOf(formatNumber(value)) }
    var isFocused by remember { mutableStateOf(false) }
    val sentValues = remember { SentValues<Float>() }
    LaunchedEffect(value) {
        val isEcho = value != null && sentValues.isEcho(value)
        if ((!isEcho || !isFocused) && !shows(text, value)) text = formatNumber(value)
    }
    LaunchedEffect(isFocused) {
        if (!isFocused) {
            sentValues.clear()
            if (!shows(text, value)) text = formatNumber(value)
        }
    }
    val isError = acceptedNumber(text, isValid) == null && !(value == null && text.isEmpty())
    CompactTextField(
        modifier = modifier.onFocusChanged { isFocused = it.isFocused }.projectBoundKeys(sentValues, holdsDraft = isError),
        value = text,
        onValueChange = { newText ->
            text = newText
            acceptedNumber(newText, isValid)?.let {
                sentValues.add(it)
                onValueChange(it)
            }
        },
        label = label,
        placeholder = placeholder,
        isError = isError,
        textWidth = textWidth,
        leading = leading,
    )
}

private fun shows(text: String, value: Float?) = if (value == null) text.isEmpty() else parseNumber(text) == value

internal fun formatNumber(value: Float?) = if (value == null) "" else if (value == value.toLong().toFloat()) value.toLong().toString() else value.toString()

internal fun parseNumber(text: String) = text.trim().replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() }

/**
 * The number [text] is, if it is one [isValid] takes.
 */
internal fun acceptedNumber(text: String, isValid: (Float) -> Boolean) = parseNumber(text)?.takeIf(isValid)
