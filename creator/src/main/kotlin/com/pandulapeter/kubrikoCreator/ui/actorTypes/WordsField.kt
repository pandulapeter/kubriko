/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.BufferedTextField
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the Block is made of, in the user's own words, as wide as the row.
 */
@Composable
internal fun WordsField(words: String, placeholder: StringResource, isSingleLine: Boolean, onWordsChange: (String) -> Unit) = BufferedTextField(
    modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
    value = words,
    onValueChange = onWordsChange,
    placeholder = stringResource(placeholder),
    isSingleLine = isSingleLine,
)
