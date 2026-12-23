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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.rememberLast
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kotlinx.coroutines.delay
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.ic_warning
import kubriko.creator.generated.resources.paste_refused
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Why what the keys or a menu asked of a list couldn't be done ([refused]), above the list for a while, after which
 * [onDone] is called. Screen readers say it as it appears.
 */
@Composable
internal fun ListNote(refused: RefusedChange?, onDone: () -> Unit) {
    LaunchedEffect(refused) {
        if (refused != null) {
            delay(NOTE_DURATION_IN_MILLISECONDS)
            onDone()
        }
    }
    val shown = rememberLast(refused)
    AnimatedVisibility(visible = refused != null) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                modifier = Modifier.size(16.dp),
                painter = painterResource(Res.drawable.ic_warning),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
            )
            if (shown != null) {
                Text(
                    text = shown.text(),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun RefusedChange.text() = when (this) {
    is RefusedChange.ClipboardProblem -> stringResource(reason)
    is RefusedChange.Rejected -> {
        val reason = rejection.toFieldError().let { stringResource(it.text, *it.arguments.toTypedArray()) }
        if (isPaste) stringResource(Res.string.paste_refused, reason) else reason
    }
}

private const val NOTE_DURATION_IN_MILLISECONDS = 6_000L
