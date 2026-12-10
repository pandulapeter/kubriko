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

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.CreatorDialog
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_keep_working
import kubriko.creator.generated.resources.action_stop_and_leave
import kubriko.creator.generated.resources.assistant_busy_message
import kubriko.creator.generated.resources.assistant_busy_title
import org.jetbrains.compose.resources.stringResource

/**
 * Asks before the project is left while the assistant runs a turn, which leaving stops. Keeping it working is the
 * default, and what Escape does.
 */
@Composable
internal fun AssistantBusyDialog(
    onStopAndLeave: () -> Unit,
    onKeepWorking: () -> Unit,
) = CreatorDialog(
    title = stringResource(Res.string.assistant_busy_title),
    maxWidth = 480.dp,
    onDismiss = onKeepWorking,
    text = { Text(stringResource(Res.string.assistant_busy_message)) },
    confirmButton = { Button(onClick = onKeepWorking) { Text(stringResource(Res.string.action_keep_working)) } },
    dismissButton = { TextButton(onClick = onStopAndLeave) { Text(stringResource(Res.string.action_stop_and_leave)) } },
)
