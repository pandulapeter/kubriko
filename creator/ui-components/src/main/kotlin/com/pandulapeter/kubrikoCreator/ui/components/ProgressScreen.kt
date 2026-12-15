/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.Res
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.action_cancel
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.progress_elapsed_minutes
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.progress_elapsed_seconds
import org.jetbrains.compose.resources.stringResource

/**
 * A screen that waits for something.
 *
 * @param detail What it does right now, under [text].
 * @param fraction How much of it is done, from 0 to 1, shown as a bar in place of the spinner, or null if that isn't known.
 * @param elapsedSeconds How long it has been going on, for something that may take minutes.
 */
@Composable
public fun ProgressScreen(
    text: String,
    onCancel: (() -> Unit)? = null,
    detail: String? = null,
    fraction: Float? = null,
    elapsedSeconds: Int? = null,
): Unit = Column(
    modifier = Modifier.fillMaxSize().padding(32.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    horizontalAlignment = Alignment.CenterHorizontally,
) {
    Box(
        modifier = Modifier.height(INDICATOR_HEIGHT),
        contentAlignment = Alignment.Center,
    ) {
        if (fraction == null) CircularProgressIndicator() else LinearProgressIndicator(progress = { fraction }, modifier = Modifier.width(INDICATOR_WIDTH))
    }
    Text(
        text = text,
        textAlign = TextAlign.Center,
    )
    if (detail != null) ProgressNote(detail)
    if (elapsedSeconds != null) {
        ProgressNote(
            if (elapsedSeconds < SECONDS_IN_A_MINUTE) {
                stringResource(Res.string.progress_elapsed_seconds, elapsedSeconds)
            } else {
                stringResource(Res.string.progress_elapsed_minutes, elapsedSeconds / SECONDS_IN_A_MINUTE, elapsedSeconds % SECONDS_IN_A_MINUTE)
            },
        )
    }
    if (onCancel != null) {
        TextButton(onClick = onCancel) {
            Text(stringResource(Res.string.action_cancel))
        }
    }
}

@Composable
private fun ProgressNote(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
)

/**
 * As tall as the spinner, so the texts stay where they are when the bar takes its place.
 */
private val INDICATOR_HEIGHT = 40.dp
private val INDICATOR_WIDTH = 240.dp
private const val SECONDS_IN_A_MINUTE = 60
