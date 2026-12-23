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

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.ui.components.Spinner
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.workspace.SessionState
import kotlinx.coroutines.delay
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.session_editing
import kubriko.creator.generated.resources.session_elapsed_minutes
import kubriko.creator.generated.resources.session_elapsed_seconds
import kubriko.creator.generated.resources.session_first_build
import kubriko.creator.generated.resources.session_playing
import kubriko.creator.generated.resources.session_playing_in_browser
import kubriko.creator.generated.resources.session_playing_on_android
import kubriko.creator.generated.resources.session_playing_on_ios
import kubriko.creator.generated.resources.session_starting
import kubriko.creator.generated.resources.session_waiting
import org.jetbrains.compose.resources.stringResource

/**
 * What the game is doing, and while it starts, what it waits for and for how long, taking the toolbar's free space so the
 * buttons after it stay at its end however long it is.
 */
@Composable
internal fun RowScope.SessionStatus(
    sessionState: SessionState,
) {
    val text = sessionState.text()
    if (text == null) {
        Spacer(Modifier.weight(1f))
        return
    }
    val isUnderWay = sessionState is SessionState.Starting && !sessionState.waitsForUser
    if (isUnderWay) {
        WithTooltip(label = text) {
            Spinner(Modifier.size(16.dp))
        }
    }
    Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WithTooltip(
            modifier = Modifier.weight(1f, fill = false),
            label = text.takeIf { sessionState is SessionState.Starting },
        ) {
            Text(
                // What waits for the user tells them itself.
                modifier = if (sessionState.waitsForUser) Modifier else Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (sessionState is SessionState.Starting && isUnderWay) ElapsedTime(sessionState.number)
    }
}

/**
 * How long the workspace's start number [start] has taken, once that is worth saying, whatever it waits for meanwhile.
 */
@Composable
private fun ElapsedTime(start: Int) {
    var seconds by remember(start) { mutableIntStateOf(0) }
    LaunchedEffect(start) {
        while (true) {
            delay(1_000)
            seconds++
        }
    }
    elapsedTextParts(seconds)?.let { (minutes, rest) ->
        Text(
            modifier = Modifier.padding(start = 6.dp),
            text = if (minutes == 0) stringResource(Res.string.session_elapsed_seconds, rest) else stringResource(Res.string.session_elapsed_minutes, minutes, rest),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/**
 * The minutes and the rest of [seconds] a start has taken, or null while it is too short to mention.
 */
internal fun elapsedTextParts(seconds: Int): Pair<Int, Int>? = if (seconds < MENTIONED_SECONDS) null else seconds / 60 to seconds % 60

private const val MENTIONED_SECONDS = 5

private val SessionState.waitsForUser get() = (this as? SessionState.Starting)?.isWaitingForUser == true

@Composable
private fun SessionState.text(): String? {
    val phase = (this as? SessionState.Starting)?.phase.takeUnless { waitsForUser }
    return when {
        phase != null -> phase.status.text(phase.arguments)
        else -> description()?.let { stringResource(it) }
    }
}

internal fun SessionState.description() = when (this) {
    SessionState.Idle -> null
    is SessionState.Starting -> when {
        isWaitingForUser -> Res.string.session_waiting
        isFirstBuild -> Res.string.session_first_build
        else -> Res.string.session_starting
    }
    is SessionState.Running -> when (mode) {
        SessionMode.EDIT -> Res.string.session_editing
        SessionMode.PLAY -> when (target.kind) {
            PlayTarget.Kind.DESKTOP -> Res.string.session_playing
            PlayTarget.Kind.WEB -> Res.string.session_playing_in_browser
            PlayTarget.Kind.ANDROID -> Res.string.session_playing_on_android
            PlayTarget.Kind.IOS -> Res.string.session_playing_on_ios
        }
    }
}
