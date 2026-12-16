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
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.customEvents.CreateCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.DeleteCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.ui.ProjectVocabulary
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.components.PanelRow
import com.pandulapeter.kubrikoCreator.ui.components.PanelSplitter
import com.pandulapeter.kubrikoCreator.ui.components.PanelWidths.Panel
import com.pandulapeter.kubrikoCreator.ui.components.rememberPanelWidth
import com.pandulapeter.kubrikoCreator.ui.components.sidePanel
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import com.pandulapeter.kubrikoCreator.workspace.Reveal
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace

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
        CustomEventList(
            modifier = Modifier.sidePanel(listWidth.widthIn(row)),
            customEvents = remember(customEvents) { customEvents.sortedBy { it.name } },
            selected = shown?.name,
            onSelected = { selected = it },
            onNew = {
                val name = freeCustomEventName(types.map { it.name } + customEvents.map { it.name })
                onCommand(Invocation(CreateCustomEvent, CreateCustomEvent.Input(name))) { selected = name }
            },
            onRename = onRename,
            onDelete = { onCommand(Invocation(DeleteCustomEvent, DeleteCustomEvent.Input(it))) {} },
        )
        PanelSplitter(listWidth, row)
        if (shown != null) {
            CustomEventDetails(
                modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                customEvent = shown,
                use = remember(shown, types, vocabulary.projectBlocks) { useOf(shown, ProjectCustomBlocks.withStandIn(types, vocabulary.projectBlocks)) },
                onCommand = onCommand,
                onCommandIfValid = onCommandIfValid,
                onRename = { onRename(shown.name, it) },
                onTypeSelected = onTypeSelected,
            )
        }
    }
}
