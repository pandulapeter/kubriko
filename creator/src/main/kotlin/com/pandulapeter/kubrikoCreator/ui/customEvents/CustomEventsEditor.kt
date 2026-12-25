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
import com.pandulapeter.kubrikoCreator.commands.folders.CreateFolder
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.RenameFolder
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.FolderGroupList
import com.pandulapeter.kubrikoCreator.ui.FolderTreeActions
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import com.pandulapeter.kubrikoCreator.ui.ProjectVocabulary
import com.pandulapeter.kubrikoCreator.ui.SidebarDragState
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.components.PanelRow
import com.pandulapeter.kubrikoCreator.ui.components.PanelSplitter
import com.pandulapeter.kubrikoCreator.ui.components.PanelWidths.Panel
import com.pandulapeter.kubrikoCreator.ui.components.rememberPanelWidth
import com.pandulapeter.kubrikoCreator.ui.components.sidePanel
import com.pandulapeter.kubrikoCreator.ui.folderDeleteOf
import com.pandulapeter.kubrikoCreator.ui.freeNameAmong
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import com.pandulapeter.kubrikoCreator.ui.usageSubjectOf
import com.pandulapeter.kubrikoCreator.workspace.Reveal
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import com.pandulapeter.kubrikoCreator.workspace.SidebarFolderExpansion
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_new_custom_event
import kubriko.creator.generated.resources.custom_events_none
import kubriko.creator.generated.resources.ic_add

/**
 * The project's custom Events, master and detail: their names in their folders on the left, the one chosen on the right
 * ([CustomEventDetails]).
 *
 * @param vocabulary The custom Events, and the shared custom Blocks, which send them too.
 * @param types Every Actor type and Manager type, for who sends and receives each and the names a new one can't take.
 * @param onCommand Applies a command, calling its `onSuccess` unless it is rejected.
 * @param onCommandIfValid Applies a command unless it is rejected, returning why it was.
 * @param panelLayout The list's width, which the user drags at its edge.
 * @param onTypeSelected Opens the editor of the type of the given name.
 * @param dragState Where custom Events and their folders are dragged to a folder.
 * @param folderExpansion Where the folders left open are kept, if anywhere.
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
    dragState: SidebarDragState,
    modifier: Modifier = Modifier,
    revealed: Reveal? = null,
    folderExpansion: SidebarFolderExpansion? = null,
) = BoxWithConstraints(modifier) {
    val customEvents = vocabulary.customEvents
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    // The first by name when something was renamed with none chosen, which stays shown whatever name comes first now.
    var steady by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(revealed) {
        (revealed?.place as? RevealedPlace.CustomEvent)?.let { selected = it.name }
    }
    val shown = shownCustomEvent(customEvents, selected ?: steady)
    val rename = { name: String, newName: String ->
        val rejection = if (newName == name) null else onCommandIfValid(Invocation(RenameCustomEvent, RenameCustomEvent.Input(name, newName)))
        if (rejection == null) {
            val stillShown = if (shown?.name == name) newName else shown?.name
            if (selected != null && selected == shown?.name) {
                selected = stillShown
            } else {
                selected = null
                steady = stillShown
            }
        }
        rejection
    }
    val listWidth = rememberPanelWidth(Panel.CUSTOM_EVENTS, panelLayout)
    val row = PanelRow(maxWidth, panelsInRow = 1)
    Row(Modifier.fillMaxSize()) {
        FolderGroupList(
            modifier = Modifier.sidePanel(listWidth.widthIn(row)),
            group = FolderGroup.CUSTOM_EVENTS,
            state = remember(customEvents, vocabulary.customEventFolders, shown?.name) { customEventGroupState(customEvents, vocabulary.customEventFolders, shown?.name) },
            pinnedName = selected,
            none = Res.string.custom_events_none,
            actions = customEventActions(
                shown = shown?.name,
                onSelected = { selected = it },
                onRename = rename,
                onFindUsages = LocalUsageFinder.current ?: {},
                onCommand = onCommand,
                onCommandIfValid = onCommandIfValid,
            ),
            dragState = dragState,
            folderExpansion = folderExpansion,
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
                onRename = { rename(shown.name, it)?.toFieldError() },
                onTypeSelected = onTypeSelected,
            )
        }
    }
}

/**
 * What the list does, each through the command for it: a folder with something in it, as a custom Event, is deleted once
 * that is confirmed, and an empty one at once. A click on the [shown] one leaves it shown.
 */
private fun customEventActions(
    shown: String?,
    onSelected: (String) -> Unit,
    onRename: (name: String, newName: String) -> Rejection?,
    onFindUsages: (RelationSubject) -> Unit,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
) = FolderTreeActions(
    onSelected = { _, name -> onSelected(name) },
    onSelectionCleared = { shown?.let(onSelected) },
    onCreateItem = { _, name -> onCommandIfValid(Invocation(CreateCustomEvent, CreateCustomEvent.Input(name))) },
    onCreateFolder = { group, path -> onCommandIfValid(Invocation(CreateFolder, CreateFolder.Input(group, path))) },
    onRenameFolder = { group, path, newName -> onCommandIfValid(Invocation(RenameFolder, RenameFolder.Input(group, path, newName))) },
    onDeleteFolder = { group, path, isEmpty ->
        val invocation = folderDeleteOf(group, path, isEmpty)
        if (invocation.input.keepsContents) onCommandIfValid(invocation) else onCommand(invocation) {}
    },
    onRenameItem = { _, name, newName -> onRename(name, newName) },
    onDeleteItem = { _, name -> onCommand(Invocation(DeleteCustomEvent, DeleteCustomEvent.Input(name))) {} },
    onFindUsages = { group, name -> onFindUsages(usageSubjectOf(group, name)) },
)
