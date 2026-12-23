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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_try_again
import kubriko.creator.generated.resources.ic_warning
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Says why the workspace's center can't show what is selected ([title]) in place of it, offering to try again when that
 * may help ([onTryAgain], named by [tryAgainLabel]), after the [actions] that do something about it.
 */
@Composable
internal fun CenterNotice(
    title: String,
    message: String,
    closeLabel: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onTryAgain: (() -> Unit)? = null,
    tryAgainLabel: StringResource = Res.string.action_try_again,
    actions: List<NoticeAction> = emptyList(),
) = Box(
    modifier = modifier.padding(32.dp),
    contentAlignment = Alignment.Center,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            modifier = Modifier.size(40.dp),
            painter = painterResource(Res.drawable.ic_warning),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            modifier = Modifier.widthIn(max = 420.dp),
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            actions.forEach { action ->
                NoticeButton(label = action.label, onClick = action.onClick, isPrimary = action.isPrimary, isEnabled = action.isEnabled)
            }
            if (onTryAgain != null) {
                NoticeButton(label = stringResource(tryAgainLabel), onClick = onTryAgain, isPrimary = actions.none { it.isPrimary })
            }
            NoticeButton(label = closeLabel, onClick = onClose, isPrimary = false)
        }
    }
}

@Composable
private fun NoticeButton(
    label: String,
    onClick: () -> Unit,
    isPrimary: Boolean,
    isEnabled: Boolean = true,
) = if (isPrimary) {
    Button(onClick = onClick, enabled = isEnabled) { Text(label) }
} else {
    OutlinedButton(onClick = onClick, enabled = isEnabled) { Text(label) }
}
