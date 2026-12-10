/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.commands.RunApprovals
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.assistant_run_allow
import kubriko.creator.generated.resources.assistant_run_decline
import kubriko.creator.generated.resources.assistant_run_request
import kubriko.creator.generated.resources.assistant_run_request_files
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The assistant's request to start the game with code an agent changed since the user last ran it
 * ([RunApprovals.RunRequest]), with Run and Don't run, which [onAnswer] sends. Nothing shows while the AI features are off.
 */
@Composable
internal fun RunApprovalCard(
    request: RunApprovals.RunRequest,
    onAnswer: (isAllowed: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!LocalIsAiEnabled.current) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(8.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = stringResource(Res.string.assistant_run_request), style = MaterialTheme.typography.bodyMedium)
        request.changedCount?.let { count ->
            Text(
                text = pluralStringResource(Res.plurals.assistant_run_request_files, count, count),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = { onAnswer(true) }) { Text(stringResource(Res.string.assistant_run_allow)) }
            TextButton(onClick = { onAnswer(false) }) { Text(stringResource(Res.string.assistant_run_decline)) }
        }
    }
}
