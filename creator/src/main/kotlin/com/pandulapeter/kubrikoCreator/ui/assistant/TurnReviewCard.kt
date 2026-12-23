/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.assistant

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ai.assistant.TranscriptItem
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_keep
import kubriko.creator.generated.resources.action_undo
import kubriko.creator.generated.resources.action_undo_turn_rest
import kubriko.creator.generated.resources.assistant_changes_kept
import kubriko.creator.generated.resources.assistant_changes_not_undone
import kubriko.creator.generated.resources.assistant_changes_others_left
import kubriko.creator.generated.resources.assistant_changes_partly_undone
import kubriko.creator.generated.resources.assistant_changes_undone
import kubriko.creator.generated.resources.assistant_changes_waiting_for_writes
import kubriko.creator.generated.resources.assistant_undo_waits
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Keep and Undo for everything a turn changed, after the agent's final answer, until one is chosen, and then which one was.
 *
 * @param isBusy Whether the conversation's next turn runs, during which none can be undone.
 */
@Composable
internal fun TurnReviewCard(
    review: TranscriptItem.TurnReview,
    isBusy: Boolean = false,
    onKeep: () -> Unit,
    onUndo: () -> Unit,
) = Row(
    modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(8.dp))
        .padding(10.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    when (review.state) {
        TranscriptItem.TurnReview.State.OFFERED -> {
            FilledTonalButton(onClick = onKeep) {
                Text(stringResource(Res.string.action_keep))
            }
            Undo(Res.string.action_undo, isBusy, onUndo)
        }
        TranscriptItem.TurnReview.State.KEPT -> Status(stringResource(Res.string.assistant_changes_kept))
        TranscriptItem.TurnReview.State.UNDONE -> Status(stringResource(Res.string.assistant_changes_undone))
        TranscriptItem.TurnReview.State.PARTLY_UNDONE -> {
            Status(stringResource(Res.string.assistant_changes_partly_undone), Modifier.weight(1f))
            Undo(Res.string.action_undo_turn_rest, isBusy, onUndo)
        }
        TranscriptItem.TurnReview.State.OTHERS_CHANGES_LEFT -> Status(stringResource(Res.string.assistant_changes_others_left))
        TranscriptItem.TurnReview.State.WAITING_FOR_WRITES -> {
            Status(stringResource(Res.string.assistant_changes_waiting_for_writes), Modifier.weight(1f))
            FilledTonalButton(onClick = onKeep) {
                Text(stringResource(Res.string.action_keep))
            }
            Undo(Res.string.action_undo, isBusy, onUndo)
        }
        TranscriptItem.TurnReview.State.NOT_UNDONE -> Status(stringResource(Res.string.assistant_changes_not_undone))
    }
}

@Composable
private fun Undo(
    text: StringResource,
    isBusy: Boolean,
    onUndo: () -> Unit,
) = WithTooltip(label = if (isBusy) stringResource(Res.string.assistant_undo_waits) else null) {
    TextButton(
        enabled = !isBusy,
        onClick = onUndo,
    ) {
        Text(stringResource(text))
    }
}

@Composable
private fun Status(
    text: String,
    modifier: Modifier = Modifier,
) = Text(
    modifier = modifier,
    text = text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.primary,
)
