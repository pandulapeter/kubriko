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
import com.pandulapeter.kubrikoCreator.ui.components.StartEllipsisText
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.assistant_build_allow
import kubriko.creator.generated.resources.assistant_build_decline
import kubriko.creator.generated.resources.assistant_build_request
import kubriko.creator.generated.resources.assistant_build_request_again
import kubriko.creator.generated.resources.assistant_run_allow
import kubriko.creator.generated.resources.assistant_run_decline
import kubriko.creator.generated.resources.assistant_run_request
import kubriko.creator.generated.resources.assistant_run_request_again
import kubriko.creator.generated.resources.assistant_run_request_files
import kubriko.creator.generated.resources.assistant_run_request_more_files
import kubriko.creator.generated.resources.assistant_run_request_silent_task
import kubriko.creator.generated.resources.assistant_run_request_uncovered
import kubriko.creator.generated.resources.assistant_run_request_unread
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The assistant's request to start the game with code an agent changed since the user last ran it, or to build the project
 * with build files one changed ([RunApprovals.RunRequest]), with a button each to allow and to decline it, which
 * [onAnswer] hears of. Nothing shows while the AI features are off.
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
        val isAskedAgain = request.changedMeanwhile.isNotEmpty()
        Text(
            text = stringResource(
                when {
                    request.isBuildOnly -> if (isAskedAgain) Res.string.assistant_build_request_again else Res.string.assistant_build_request
                    isAskedAgain -> Res.string.assistant_run_request_again
                    else -> Res.string.assistant_run_request
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (isAskedAgain) ChangedFiles(request.changedMeanwhile)
        request.changedCount?.takeIf { it > 0 }?.let { count ->
            Text(
                text = pluralStringResource(Res.plurals.assistant_run_request_files, count, count),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (request.isAnyTaskSilent) {
                Text(
                    text = stringResource(Res.string.assistant_run_request_silent_task),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val uncovered = request.uncovered - request.changedMeanwhile.toSet()
        if (uncovered.isNotEmpty()) {
            Text(
                text = stringResource(Res.string.assistant_run_request_uncovered),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            ChangedFiles(uncovered)
        }
        if (request.unread.isNotEmpty()) {
            Text(
                text = stringResource(Res.string.assistant_run_request_unread),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            ChangedFiles(request.unread)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(onClick = { onAnswer(true) }) { Text(stringResource(if (request.isBuildOnly) Res.string.assistant_build_allow else Res.string.assistant_run_allow)) }
            TextButton(onClick = { onAnswer(false) }) { Text(stringResource(if (request.isBuildOnly) Res.string.assistant_build_decline else Res.string.assistant_run_decline)) }
        }
    }
}

/**
 * The [paths] that changed or may have, the first ones by name and the rest counted, so the answers stay in sight.
 */
@Composable
private fun ChangedFiles(paths: List<String>) = Column {
    paths.take(MAXIMUM_NAMED_FILES).forEach { StartEllipsisText(text = it, style = MaterialTheme.typography.bodySmall) }
    val rest = paths.size - MAXIMUM_NAMED_FILES
    if (rest > 0) Text(text = pluralStringResource(Res.plurals.assistant_run_request_more_files, rest, rest), style = MaterialTheme.typography.bodySmall)
}

private const val MAXIMUM_NAMED_FILES = 5
