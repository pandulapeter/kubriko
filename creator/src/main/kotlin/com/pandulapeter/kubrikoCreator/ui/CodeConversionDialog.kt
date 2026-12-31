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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CodeConversion
import com.pandulapeter.kubrikoCreator.template.ProposedFileChange
import com.pandulapeter.kubrikoCreator.ui.components.CreatorDialog
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_commit_first
import kubriko.creator.generated.resources.action_convert_to_code
import kubriko.creator.generated.resources.action_not_now
import kubriko.creator.generated.resources.code_conversion_by_hand
import kubriko.creator.generated.resources.code_conversion_created
import kubriko.creator.generated.resources.code_conversion_imports_to_change
import kubriko.creator.generated.resources.code_conversion_message
import kubriko.creator.generated.resources.code_conversion_reading
import kubriko.creator.generated.resources.code_conversion_title
import kubriko.creator.generated.resources.project_upgrade_file_deleted
import org.jetbrains.compose.resources.stringResource

/**
 * Shows what converting the Actor type [actorType] to code changes before it is made, as [conversionOf] reads it: the
 * class it creates, the change to `GameSerialization.kt` (the user's), and the files it deletes, or why it can't be
 * converted.
 *
 * @param onConvert Converts it, passing the conversion's ID, so only the change shown is made.
 * @param onCommitFirst Commits the project as it is, or null if there is nothing to commit.
 */
@Composable
internal fun CodeConversionDialog(
    actorType: String,
    conversionOf: suspend (String) -> CodeConversion,
    onConvert: (changeId: String) -> Unit,
    onCommitFirst: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var conversion by remember(actorType) { mutableStateOf<CodeConversion?>(null) }
    LaunchedEffect(actorType, conversionOf) { conversion = conversionOf(actorType) }
    val proposed = conversion as? CodeConversion.Proposed
    CreatorDialog(
        title = stringResource(Res.string.code_conversion_title, actorType),
        maxWidth = 760.dp,
        onDismiss = onDismiss,
        isTextScrolled = false,
        text = {
            Column(
                modifier = Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (val current = conversion) {
                    null -> Text(stringResource(Res.string.code_conversion_reading, actorType))
                    is CodeConversion.Refused -> Text(text = current.rejection.reason.text(current.rejection.arguments), color = MaterialTheme.colorScheme.error)
                    is CodeConversion.Proposed -> ConversionChanges(current)
                }
            }
        },
        confirmButton = {
            Button(onClick = { proposed?.let { onConvert(it.id) } }, enabled = proposed != null) { Text(stringResource(Res.string.action_convert_to_code)) }
        },
        dismissButton = {
            Row {
                if (onCommitFirst != null && proposed != null) TextButton(onClick = onCommitFirst) { Text(stringResource(Res.string.action_commit_first)) }
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_not_now)) }
            }
        },
    )
}

/**
 * What [conversion] changes: the created class by its path, the changed files as diffs, the deleted ones by their
 * paths, and what is left to the user (imports of the class from the generated package too).
 */
@Composable
private fun ConversionChanges(conversion: CodeConversion.Proposed) {
    Text(stringResource(Res.string.code_conversion_message, conversion.actorType))
    conversion.changes.forEach { change -> ConversionChange(change) }
    if (conversion.importsToChange.isNotEmpty()) {
        Text(
            text = stringResource(Res.string.code_conversion_imports_to_change, conversion.actorType, conversion.importsToChange.joinToString()),
            color = MaterialTheme.colorScheme.error,
        )
    }
    if (conversion.byHand.isNotEmpty()) {
        Text(
            text = stringResource(Res.string.code_conversion_by_hand, conversion.actorType, conversion.byHand.joinToString()),
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Composable
private fun ConversionChange(change: ProposedFileChange) = when {
    change.isNew -> ChangedPath(stringResource(Res.string.code_conversion_created, change.path))
    change.after == null -> ChangedPath(stringResource(Res.string.project_upgrade_file_deleted, change.path))
    else -> FileDiff(change)
}

@Composable
private fun ChangedPath(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.primary,
)
