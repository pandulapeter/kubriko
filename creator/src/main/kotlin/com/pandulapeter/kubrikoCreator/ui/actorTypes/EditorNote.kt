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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import kotlinx.coroutines.delay
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_close
import kubriko.creator.generated.resources.ic_close
import kubriko.creator.generated.resources.ic_warning
import org.jetbrains.compose.resources.painterResource

/**
 * Something the user has to know about what they asked of a list, above it in the list's [EditorNotes], which screen readers say
 * as it appears. It goes when it is closed ([onClose]), or on its own after a while unless it [isKept].
 *
 * @param identity What tells it apart from the one before it in its place, which starts the while over.
 */
@Composable
internal fun EditorNote(
    identity: Any?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    isKept: Boolean = false,
    text: @Composable ColumnScope.() -> Unit,
) {
    val currentOnClose by rememberUpdatedState(onClose)
    LaunchedEffect(identity, isKept) {
        if (!isKept) {
            delay(DURATION_IN_MILLISECONDS)
            currentOnClose()
        }
    }
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(Res.drawable.ic_warning),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
        )
        Column(
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(2.dp),
            content = text,
        )
        IconActionButton(
            icon = Res.drawable.ic_close,
            label = Res.string.action_close,
            onClick = onClose,
            isSmall = true,
        )
    }
}

private const val DURATION_IN_MILLISECONDS = 6_000L
