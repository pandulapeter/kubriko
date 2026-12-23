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

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle

/**
 * A [CompactTextField] for a value whose changes may reach the model later ([FieldDraft]).
 */
@Composable
public fun BufferedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    isError: Boolean = false,
    isSingleLine: Boolean = true,
    isWrapping: Boolean = true,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    leading: (@Composable () -> Unit)? = null,
) {
    val draft = rememberFieldDraft(value, format = { it.orEmpty() }, shows = { text, shown -> text == shown })
    CompactTextField(
        modifier = modifier.draftField(draft, holdsDraft = isError),
        value = draft.text,
        onValueChange = { newText -> draft.change(newText, newText, onValueChange) },
        label = label,
        placeholder = placeholder,
        isError = isError,
        isSingleLine = isSingleLine,
        isWrapping = isWrapping,
        textStyle = textStyle,
        leading = leading,
    )
}
