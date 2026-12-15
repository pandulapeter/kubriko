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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind

/**
 * The name of a type of [kind], in its color, that a click opens.
 */
@Composable
internal fun TypeLink(
    name: String,
    kind: BlockTypeKind,
    onClick: () -> Unit,
) = TextButton(
    modifier = Modifier.heightIn(max = 32.dp),
    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
    onClick = onClick,
) {
    Text(
        text = name,
        color = kind.accent.color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
