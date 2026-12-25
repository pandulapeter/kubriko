/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.code

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.CreatorDialog
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_cancel
import kubriko.creator.generated.resources.action_dont_save
import kubriko.creator.generated.resources.action_keep_mine
import kubriko.creator.generated.resources.action_load_change
import kubriko.creator.generated.resources.code_conflict_note
import kubriko.creator.generated.resources.code_uneditable_note
import kubriko.creator.generated.resources.page_unsaved_dialog_title
import org.jetbrains.compose.resources.stringResource

/**
 * Asks what becomes of what was typed into the file [name] before it is left, when saving it again can't help: the file was
 * changed elsewhere, so one of the two has to go, or it can't be edited any more.
 *
 * @param onKeepMine Saves what is typed over the change, or null if it can't be saved.
 * @param onDiscard Leaves the file as it was changed.
 */
@Composable
internal fun CodeUnsavedDialog(
    name: String,
    onKeepMine: (() -> Unit)?,
    onDiscard: () -> Unit,
    onDismiss: () -> Unit,
) = CreatorDialog(
    title = stringResource(Res.string.page_unsaved_dialog_title, name),
    maxWidth = 480.dp,
    onDismiss = onDismiss,
    text = { Text(stringResource(if (onKeepMine == null) Res.string.code_uneditable_note else Res.string.code_conflict_note)) },
    confirmButton = {
        if (onKeepMine == null) Button(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } else Button(onClick = onKeepMine) { Text(stringResource(Res.string.action_keep_mine)) }
    },
    dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onKeepMine != null) TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
            TextButton(onClick = onDiscard) { Text(stringResource(if (onKeepMine == null) Res.string.action_dont_save else Res.string.action_load_change)) }
        }
    },
)
