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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.GeneratedCodeLocation
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_discard_changes_made_by_hand
import kubriko.creator.generated.resources.action_not_now
import kubriko.creator.generated.resources.generated_file_changed_by_hand
import kubriko.creator.generated.resources.generated_file_discard_message
import kubriko.creator.generated.resources.ic_warning
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Tells that generated files every project has ([files], by name) were changed outside Kubriko Creator, which stopped
 * updating them, offering to throw each one's edits away once confirmed.
 */
@Composable
internal fun GeneratedCodeNotice(
    files: List<String>,
    onDiscard: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) = Surface(
    modifier = modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.tertiaryContainer,
) {
    var confirming by remember { mutableStateOf<String?>(null) }
    Row(
        modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(18.dp),
            painter = painterResource(Res.drawable.ic_warning),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
        )
        Column(
            modifier = Modifier.weight(1f),
        ) {
            files.forEach { file ->
                ChangedFileRow(file = file, onDiscard = { confirming = file })
            }
        }
        TextButton(
            onClick = onDismiss,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onTertiaryContainer),
        ) {
            Text(stringResource(Res.string.action_not_now))
        }
    }
    confirming?.let { file ->
        DiscardEditsConfirmation(
            fileName = GeneratedCodeLocation.fileNameOf(file),
            message = stringResource(Res.string.generated_file_discard_message),
            onConfirm = {
                confirming = null
                onDiscard(file)
            },
            onDismiss = { confirming = null },
        )
    }
}

@Composable
private fun ChangedFileRow(
    file: String,
    onDiscard: () -> Unit,
) = Row(
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        modifier = Modifier.weight(1f),
        text = stringResource(Res.string.generated_file_changed_by_hand, GeneratedCodeLocation.fileNameOf(file)),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
    )
    Button(
        onClick = onDiscard,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.tertiary,
            contentColor = MaterialTheme.colorScheme.onTertiary,
        ),
    ) {
        Text(stringResource(Res.string.action_discard_changes_made_by_hand))
    }
}
