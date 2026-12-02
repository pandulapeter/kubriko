/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.customEvents

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.customEvents.CreateCustomEvent
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.workspace.Reveal
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_new_custom_event
import kubriko.creator.generated.resources.custom_events
import kubriko.creator.generated.resources.custom_events_none
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_send
import org.jetbrains.compose.resources.stringResource

/**
 * The project's custom Events, master and detail: their names on the left, the one chosen on the right
 * ([CustomEventDetails]).
 *
 * @param types Every Actor type and Manager type, for who sends and receives each and the names a new one can't take.
 * @param onCommand Applies a command, calling its `onSuccess` unless it is rejected.
 * @param onCommandIfValid Applies a command unless it is rejected, returning why it was.
 * @param revealed The place the user or the AI went to, which chooses the custom Event shown when it names one.
 */
@Composable
internal fun CustomEventsEditor(
    customEvents: List<CustomEventDefinition>,
    types: List<BlockTypeDefinition>,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
    modifier: Modifier = Modifier,
    revealed: Reveal? = null,
) = Row(modifier = modifier) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(revealed) {
        (revealed?.place as? RevealedPlace.CustomEvent)?.let { selected = it.name }
    }
    val shown = shownCustomEvent(customEvents, selected)
    CustomEventList(
        modifier = Modifier.width(220.dp).fillMaxHeight(),
        customEvents = remember(customEvents) { customEvents.sortedBy { it.name } },
        selected = shown?.name,
        onSelected = { selected = it },
        onNew = {
            val name = freeCustomEventName(types.map { it.name } + customEvents.map { it.name })
            onCommand(Invocation(CreateCustomEvent, CreateCustomEvent.Input(name))) { selected = name }
        },
    )
    if (shown != null) {
        CustomEventDetails(
            modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            customEvent = shown,
            otherNames = types.map { it.name } + customEvents.map { it.name }.filter { it != shown.name },
            use = remember(shown, types) { useOf(shown, types) },
            onCommand = onCommand,
            onCommandIfValid = onCommandIfValid,
            onRenamed = { selected = it },
        )
    }
}

@Composable
private fun CustomEventList(
    customEvents: List<CustomEventDefinition>,
    selected: String?,
    onSelected: (String) -> Unit,
    onNew: () -> Unit,
    modifier: Modifier = Modifier,
) = Column(modifier = modifier) {
    PanelHeader(
        icon = Res.drawable.ic_send,
        title = stringResource(Res.string.custom_events),
    ) {
        IconActionButton(icon = Res.drawable.ic_add, label = Res.string.action_new_custom_event, onClick = onNew)
    }
    if (customEvents.isEmpty()) {
        Text(
            modifier = Modifier.padding(12.dp),
            text = stringResource(Res.string.custom_events_none),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    LazyColumn {
        items(customEvents, key = { it.name }) { customEvent ->
            val isSelected = customEvent.name == selected
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)
                    .clickable { onSelected(customEvent.name) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(text = customEvent.name, style = MaterialTheme.typography.bodyMedium)
                customEvent.description?.let {
                    Text(text = it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}
