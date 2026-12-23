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

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ai.assistant.TranscriptItem
import com.pandulapeter.kubrikoCreator.commands.ChangeRecord
import com.pandulapeter.kubrikoCreator.ui.LocalPlaceOpening
import com.pandulapeter.kubrikoCreator.ui.commandTitleText
import com.pandulapeter.kubrikoCreator.ui.components.LocalSystemOpening
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.description
import kotlinx.coroutines.delay
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_undo_turn_changes
import kubriko.creator.generated.resources.action_undo_turn_rest
import kubriko.creator.generated.resources.ai_activity_step_with_target
import kubriko.creator.generated.resources.assistant_changes_more
import kubriko.creator.generated.resources.assistant_changes_not_undone
import kubriko.creator.generated.resources.assistant_changes_others_left
import kubriko.creator.generated.resources.assistant_changes_partly_undone
import kubriko.creator.generated.resources.assistant_changes_show_some
import kubriko.creator.generated.resources.assistant_changes_title
import kubriko.creator.generated.resources.assistant_changes_undone
import kubriko.creator.generated.resources.assistant_changes_waiting_for_writes
import kubriko.creator.generated.resources.assistant_undo_waits
import kubriko.creator.generated.resources.game_map_show_all
import kubriko.creator.generated.resources.health_hints_fewer
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What a turn changed in the project, listed before the agent's final answer: the first few changes, or as many as a card
 * can hold once asked for, each leading to its place in the editor. It offers to undo them all while that can be done, and
 * then says what became of them.
 *
 * @param review Whether the changes can still be undone, or what was done about them, or null while the turn runs.
 * @param isBusy Whether the conversation's next turn runs, during which none can be undone.
 * @param showsUndo Whether the card offers the undo itself, rather than a [TurnReviewCard] after the answer.
 */
@Composable
internal fun TurnChangesCard(
    changes: TranscriptItem.TurnChanges,
    review: TranscriptItem.TurnReview.State? = null,
    isBusy: Boolean = false,
    showsUndo: Boolean = false,
    onUndo: () -> Unit = {},
) = Column(
    modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(8.dp))
        .padding(vertical = 10.dp),
) {
    Text(
        modifier = Modifier.padding(horizontal = SIDE_PADDING).padding(bottom = 4.dp),
        text = stringResource(Res.string.assistant_changes_title),
        style = MaterialTheme.typography.labelLarge,
    )
    var isExpanded by remember { mutableStateOf(false) }
    val count = changes.changes.size
    val expandedCount = minOf(count, MOST_CHANGES)
    changes.changes.take(if (isExpanded) expandedCount else SHOWN_CHANGES).forEach { TurnChange(it) }
    if (isExpanded && count > expandedCount) {
        Text(
            modifier = Modifier.padding(horizontal = SIDE_PADDING, vertical = 4.dp),
            text = stringResource(Res.string.assistant_changes_more, count - expandedCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (count > SHOWN_CHANGES) {
        QuietButton(
            text = when {
                isExpanded -> stringResource(Res.string.health_hints_fewer)
                expandedCount < count -> stringResource(Res.string.assistant_changes_show_some, expandedCount, count)
                else -> stringResource(Res.string.game_map_show_all, count)
            },
            onClick = { isExpanded = !isExpanded },
        )
    }
    when (review) {
        TranscriptItem.TurnReview.State.OFFERED -> if (showsUndo) UndoButton(Res.string.action_undo_turn_changes, isBusy, onUndo)
        TranscriptItem.TurnReview.State.UNDONE -> Outcome(Res.string.assistant_changes_undone)
        TranscriptItem.TurnReview.State.PARTLY_UNDONE -> {
            Outcome(Res.string.assistant_changes_partly_undone)
            if (showsUndo) UndoButton(Res.string.action_undo_turn_rest, isBusy, onUndo)
        }
        TranscriptItem.TurnReview.State.OTHERS_CHANGES_LEFT -> Outcome(Res.string.assistant_changes_others_left)
        TranscriptItem.TurnReview.State.WAITING_FOR_WRITES -> {
            Outcome(Res.string.assistant_changes_waiting_for_writes)
            if (showsUndo) UndoButton(Res.string.action_undo_turn_changes, isBusy, onUndo)
        }
        TranscriptItem.TurnReview.State.NOT_UNDONE -> Outcome(Res.string.assistant_changes_not_undone)
        TranscriptItem.TurnReview.State.KEPT, null -> Unit
    }
}

/**
 * Undoes the turn, once: the undo takes a moment, and is offered again only if something is left to undo. Says why it waits
 * while the conversation [isBusy].
 */
@Composable
private fun UndoButton(
    text: StringResource,
    isBusy: Boolean,
    onUndo: () -> Unit,
) {
    var isUndoing by remember { mutableStateOf(false) }
    LaunchedEffect(isUndoing) {
        if (isUndoing) {
            delay(UNDO_RETRY_DELAY_IN_MILLISECONDS)
            isUndoing = false
        }
    }
    WithTooltip(label = if (isBusy) stringResource(Res.string.assistant_undo_waits) else null) {
        QuietButton(
            text = stringResource(text),
            isEnabled = !isUndoing && !isBusy,
            onClick = {
                isUndoing = true
                onUndo()
            },
        )
    }
}

@Composable
private fun Outcome(
    text: StringResource,
) = Text(
    modifier = Modifier.padding(horizontal = SIDE_PADDING, vertical = 4.dp),
    text = stringResource(text),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.primary,
)

/**
 * A [change] of the turn, which a click goes to if the editor shows what it changed.
 */
@Composable
private fun TurnChange(
    change: ChangeRecord,
) {
    val title = commandTitleText(change.commandName)
    val place = change.target?.description()
    val text = place?.let { stringResource(Res.string.ai_activity_step_with_target, title, it) } ?: title
    val opening = LocalPlaceOpening.current
    val systemOpening = LocalSystemOpening.current
    val target = change.target?.takeIf(opening::canOpen)
    val interactions = remember { MutableInteractionSource() }
    val isHovered by interactions.collectIsHoveredAsState()
    WithTooltip(label = text) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (target == null) {
                        Modifier
                    } else {
                        Modifier.clickable(interactionSource = interactions, indication = LocalIndication.current, role = Role.Button) {
                            if (!opening.open(target)) systemOpening.tellUnopened(place.orEmpty())
                        }
                    },
                )
                .heightIn(min = 24.dp)
                .padding(horizontal = SIDE_PADDING),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = if (target != null && isHovered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * A button of the card's own, lined up with its text.
 */
@Composable
private fun QuietButton(
    text: String,
    onClick: () -> Unit,
    isEnabled: Boolean = true,
) = TextButton(
    modifier = Modifier.padding(start = SIDE_PADDING - QUIET_BUTTON_PADDING).height(28.dp),
    contentPadding = PaddingValues(horizontal = QUIET_BUTTON_PADDING),
    enabled = isEnabled,
    onClick = onClick,
) {
    Text(text = text, style = MaterialTheme.typography.labelMedium)
}

private const val SHOWN_CHANGES = 8

/**
 * The most changes listed on request, all of them composed at once in one item of the transcript's list.
 */
private const val MOST_CHANGES = 60
private const val UNDO_RETRY_DELAY_IN_MILLISECONDS = 10_000L
private val SIDE_PADDING = 10.dp
private val QUIET_BUTTON_PADDING = 8.dp
