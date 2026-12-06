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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.state_event_subject
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The Events of a state, about it or limited to it, as chips opening each by its index among the type's Events.
 */
@Composable
internal fun StateEvents(
    events: List<IndexedValue<EventDefinition>>,
    scope: BlockScope,
    selectedEventIndex: Int?,
    onEventSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) = FlowRow(
    modifier = modifier.padding(bottom = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    events.forEach { (index, event) ->
        StateEventChip(
            title = event.chipTitleIn(scope),
            event = event,
            isSelected = index == selectedEventIndex,
            onClick = { onEventSelected(index) },
        )
    }
}

@Composable
private fun EventDefinition.chipTitleIn(scope: BlockScope): String {
    val title = titleIn(scope)
    return subjectIn(scope)?.takeUnless { type.isAboutState }?.let { stringResource(Res.string.state_event_subject, title, it) } ?: title
}

@Composable
private fun StateEventChip(
    title: String,
    event: EventDefinition,
    isSelected: Boolean,
    onClick: () -> Unit,
) = Row(
    modifier = Modifier
        .clip(MaterialTheme.shapes.small)
        .background(if (isSelected) Accent.EVENT.container else MaterialTheme.colorScheme.surfaceContainerHigh)
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(
        modifier = Modifier.size(14.dp),
        painter = painterResource(event.type.icon),
        contentDescription = null,
        tint = Accent.EVENT.color,
    )
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
