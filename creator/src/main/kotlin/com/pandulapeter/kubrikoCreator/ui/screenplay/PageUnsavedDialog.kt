/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.screenplay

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
import kubriko.creator.generated.resources.action_put_page_back
import kubriko.creator.generated.resources.action_try_again
import kubriko.creator.generated.resources.page_unsaved_dialog_gone
import kubriko.creator.generated.resources.page_unsaved_dialog_message
import kubriko.creator.generated.resources.page_unsaved_dialog_title
import org.jetbrains.compose.resources.stringResource

/**
 * Asks what becomes of what was typed into the page [name], which couldn't be saved, before the page is left.
 *
 * @param onSave Saves it again, or puts the page back if its file [isGone].
 */
@Composable
internal fun PageUnsavedDialog(
    name: String,
    isGone: Boolean,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onDismiss: () -> Unit,
) = CreatorDialog(
    title = stringResource(Res.string.page_unsaved_dialog_title, name),
    maxWidth = 480.dp,
    onDismiss = onDismiss,
    text = { Text(stringResource(if (isGone) Res.string.page_unsaved_dialog_gone else Res.string.page_unsaved_dialog_message)) },
    confirmButton = { Button(onClick = onSave) { Text(stringResource(if (isGone) Res.string.action_put_page_back else Res.string.action_try_again)) } },
    dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
            TextButton(onClick = onDiscard) { Text(stringResource(Res.string.action_dont_save)) }
        }
    },
)
