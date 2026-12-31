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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlock
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocks
import com.pandulapeter.kubrikoCreator.template.LineDiff
import com.pandulapeter.kubrikoCreator.ui.DiffLines
import com.pandulapeter.kubrikoCreator.ui.components.CreatorDialog
import com.pandulapeter.kubrikoCreator.ui.components.FieldErrorText
import com.pandulapeter.kubrikoCreator.ui.components.scrollEdgeFades
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_cancel
import kubriko.creator.generated.resources.diff_too_large
import org.jetbrains.compose.resources.stringResource

/**
 * One of the user's own Blocks, or the project's copy of one, as it is ([before]) and as it would become ([after]).
 */
internal data class MyBlockChange(
    val before: MyBlock,
    val after: MyBlock,
)

/**
 * Shows what is different in each of [changes], whose Blocks may call those of [library], and makes them once the user says so.
 *
 * @param onConfirm Makes them, or returns why they can't be made.
 */
@Composable
internal fun MyBlockComparisonDialog(
    title: String,
    message: String,
    confirmLabel: String,
    changes: List<MyBlockChange>,
    library: MyBlocks,
    onConfirm: () -> Rejection?,
    onDismiss: () -> Unit,
) {
    var refused by remember { mutableStateOf<Rejection?>(null) }
    CreatorDialog(
        title = title,
        maxWidth = 640.dp,
        onDismiss = onDismiss,
        isTextScrolled = false,
        confirmButton = {
            TextButton(onClick = { refused = onConfirm().also { if (it == null) onDismiss() } }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = message, style = MaterialTheme.typography.bodyMedium)
            val scroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .scrollEdgeFades(scroll, AlertDialogDefaults.containerColor, length = 24.dp)
                    .verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                changes.forEach { Difference(it, library) }
            }
            refused?.let { FieldErrorText(it.toFieldError()) }
        }
    }
}

@Composable
private fun Difference(change: MyBlockChange, library: MyBlocks) {
    val before = myBlockText(change.before, library)
    val after = myBlockText(change.after, library)
    val lines = remember(before, after) { if (LineDiff.isSmallEnough(before, after)) LineDiff.of(before, after) else null }
    if (lines == null) {
        Text(text = stringResource(Res.string.diff_too_large), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        DiffLines(lines = lines, isWrapped = true)
    }
}
