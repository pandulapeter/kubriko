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

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.StandIn
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.customEvents.CreateCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.DeleteCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.NamedItem
import com.pandulapeter.kubrikoCreator.ui.NamedItemList
import com.pandulapeter.kubrikoCreator.ui.NamedItemTexts
import com.pandulapeter.kubrikoCreator.ui.ProjectVocabulary
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.components.PanelRow
import com.pandulapeter.kubrikoCreator.ui.components.PanelSplitter
import com.pandulapeter.kubrikoCreator.ui.components.PanelWidths.Panel
import com.pandulapeter.kubrikoCreator.ui.components.rememberPanelWidth
import com.pandulapeter.kubrikoCreator.ui.components.sidePanel
import com.pandulapeter.kubrikoCreator.ui.freeNameAmong
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import com.pandulapeter.kubrikoCreator.workspace.Reveal
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_delete_custom_event
import kubriko.creator.generated.resources.action_new_custom_event
import kubriko.creator.generated.resources.custom_event_name_placeholder
import kubriko.creator.generated.resources.custom_events
import kubriko.creator.generated.resources.custom_events_none
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_send

/**
 * The project's custom Events, master and detail: their names on the left, the one chosen on the right
 * ([CustomEventDetails]).
 *
 * @param vocabulary The custom Events, and the shared custom Blocks, which send them too.
 * @param types Every Actor type and Manager type, for who sends and receives each and the names a new one can't take.
 * @param onCommand Applies a command, calling its `onSuccess` unless it is rejected.
 * @param onCommandIfValid Applies a command unless it is rejected, returning why it was.
 * @param panelLayout The list's width, which the user drags at its edge.
 * @param onTypeSelected Opens the editor of the type of the given name.
 * @param revealed The place the user or the AI went to, which chooses the custom Event shown when it names one.
 */
@Composable
internal fun CustomEventsEditor(
    vocabulary: ProjectVocabulary,
    types: List<BlockTypeDefinition>,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
    panelLayout: PanelLayout,
    onTypeSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    revealed: Reveal? = null,
) = BoxWithConstraints(modifier) {
    val customEvents = vocabulary.customEvents
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(revealed) {
        (revealed?.place as? RevealedPlace.CustomEvent)?.let { selected = it.name }
    }
    val shown = shownCustomEvent(customEvents, selected)
    val onRename = { name: String, newName: String ->
        val rejection = onCommandIfValid(Invocation(RenameCustomEvent, RenameCustomEvent.Input(name, newName)))
        // The one shown stays so, also when it was only the first by name and the new name comes before it.
        if (rejection == null) selected = if (shown?.name == name) newName else shown?.name
        rejection?.toFieldError()
    }
    val listWidth = rememberPanelWidth(Panel.CUSTOM_EVENTS, panelLayout)
    val row = PanelRow(maxWidth, panelsInRow = 1)
    Row(Modifier.fillMaxSize()) {
        NamedItemList(
            modifier = Modifier.sidePanel(listWidth.widthIn(row)),
            items = remember(customEvents) { customEvents.sortedBy { it.name }.map { NamedItem(it.name, it.description) } },
            icon = Res.drawable.ic_send,
            texts = LIST_TEXTS,
            subjectOf = RelationSubject::CustomEvent,
            selected = shown?.name,
            onSelected = { selected = it },
            onRename = onRename,
            onDelete = { onCommand(Invocation(DeleteCustomEvent, DeleteCustomEvent.Input(it))) {} },
        ) { onMade ->
            IconActionButton(
                icon = Res.drawable.ic_add,
                label = Res.string.action_new_custom_event,
                onClick = {
                    val name = freeNameAmong(types.map { it.name } + customEvents.map { it.name } + vocabulary.cast.map { it.name }, base = "NewEvent")
                    onCommand(Invocation(CreateCustomEvent, CreateCustomEvent.Input(name))) {
                        selected = name
                        onMade(name)
                    }
                },
            )
        }
        PanelSplitter(listWidth, row)
        if (shown != null) {
            CustomEventDetails(
                modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                customEvent = shown,
                use = remember(shown, types, vocabulary.definitions) { useOf(shown, StandIn.addedTo(types, vocabulary.definitions)) },
                onCommand = onCommand,
                onCommandIfValid = onCommandIfValid,
                onRename = { onRename(shown.name, it) },
                onTypeSelected = onTypeSelected,
            )
        }
    }
}

private val LIST_TEXTS = NamedItemTexts(
    title = Res.string.custom_events,
    none = Res.string.custom_events_none,
    namePlaceholder = Res.string.custom_event_name_placeholder,
    delete = Res.string.action_delete_custom_event,
)
