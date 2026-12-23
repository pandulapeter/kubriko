/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_run_changed_code
import kubriko.creator.generated.resources.ic_play
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Runs the code that changed since the user last ran it ([onClick]), by starting the game that waits for it or updating the
 * one that plays, named in words, or only by its tooltip when [isCompact].
 */
@Composable
internal fun RunChangedCodeButton(
    isCompact: Boolean,
    onClick: () -> Unit,
) = if (isCompact) {
    IconActionButton(
        icon = Res.drawable.ic_play,
        label = Res.string.action_run_changed_code,
        onClick = onClick,
        tint = MaterialTheme.colorScheme.primary,
    )
} else {
    TextButton(
        modifier = Modifier.height(32.dp),
        contentPadding = PaddingValues(horizontal = 8.dp),
        onClick = onClick,
    ) {
        Icon(modifier = Modifier.size(16.dp), painter = painterResource(Res.drawable.ic_play), contentDescription = null)
        Text(modifier = Modifier.padding(start = 6.dp), text = stringResource(Res.string.action_run_changed_code), maxLines = 1)
    }
}
