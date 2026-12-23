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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.workspace.GameStartWait
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_play_after_assistant
import kubriko.creator.generated.resources.action_play_now
import kubriko.creator.generated.resources.action_stop
import kubriko.creator.generated.resources.action_stop_game
import kubriko.creator.generated.resources.game_start_after_assistant_notice
import kubriko.creator.generated.resources.game_start_again_after_assistant_notice
import kubriko.creator.generated.resources.game_start_again_waiting_notice
import kubriko.creator.generated.resources.game_start_again_waiting_uncompared_notice
import kubriko.creator.generated.resources.game_start_waiting_notice
import kubriko.creator.generated.resources.game_start_waiting_uncompared_notice
import kubriko.creator.generated.resources.ic_play
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Tells that the game the user started waits for them, since its code changed before it could start ([wait]), and what they
 * can do about it: play it now, play it once the assistant is done, while one works, or not play it at all.
 *
 * @param isGamePlaying Whether the game it takes the place of still plays, which [onStop] stops too.
 */
@Composable
internal fun GameStartWaitingNotice(
    wait: GameStartWait,
    isGamePlaying: Boolean,
    onPlayNow: () -> Unit,
    onPlayOnceAssistantIsDone: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) = Surface(
    modifier = modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.tertiaryContainer,
) {
    val quietColors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onTertiaryContainer)
    Row(
        modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(18.dp),
            painter = painterResource(Res.drawable.ic_play),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onTertiaryContainer,
        )
        Text(
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            text = stringResource(wait.description(isGamePlaying)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
        TextButton(onClick = onStop, colors = quietColors) {
            Text(text = stringResource(if (isGamePlaying) Res.string.action_stop_game else Res.string.action_stop), maxLines = 1)
        }
        if (wait.isAssistantAtWork && !wait.startsOnceAssistantIsDone) {
            TextButton(onClick = onPlayOnceAssistantIsDone, colors = quietColors) {
                Text(text = stringResource(Res.string.action_play_after_assistant), maxLines = 1)
            }
        }
        Button(
            onClick = onPlayNow,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
            ),
        ) {
            Text(text = stringResource(Res.string.action_play_now), maxLines = 1)
        }
    }
}

internal fun GameStartWait.description(isGamePlaying: Boolean) = when {
    startsOnceAssistantIsDone -> if (isGamePlaying) Res.string.game_start_again_after_assistant_notice else Res.string.game_start_after_assistant_notice
    isUncompared -> if (isGamePlaying) Res.string.game_start_again_waiting_uncompared_notice else Res.string.game_start_waiting_uncompared_notice
    else -> if (isGamePlaying) Res.string.game_start_again_waiting_notice else Res.string.game_start_waiting_notice
}
