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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.FieldError
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.NewNameField
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.ui.keepInView
import com.pandulapeter.kubrikoCreator.ui.renameAction
import com.pandulapeter.kubrikoCreator.ui.renamedByShortcut
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_delete_custom_event
import kubriko.creator.generated.resources.action_find_usages
import kubriko.creator.generated.resources.action_more_options
import kubriko.creator.generated.resources.action_new_custom_event
import kubriko.creator.generated.resources.action_rename
import kubriko.creator.generated.resources.custom_event_name_placeholder
import kubriko.creator.generated.resources.custom_events
import kubriko.creator.generated.resources.custom_events_none
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.ic_search
import kubriko.creator.generated.resources.ic_send
import org.jetbrains.compose.resources.stringResource

/**
 * The [customEvents] by name, the [selected] one lit up. A click on one shows it, and its menu (a right-click or its ⋮)
 * renames it in its row, finds its usages, and deletes it. Once renamed, or left as it was with Escape, the row has the
 * focus again.
 *
 * @param onRename Renames one to a name other than its own, or returns why the name can't be used.
 */
@Composable
internal fun CustomEventList(
    customEvents: List<CustomEventDefinition>,
    selected: String?,
    onSelected: (String) -> Unit,
    onNew: () -> Unit,
    onRename: (name: String, newName: String) -> FieldError?,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) = Column(modifier = modifier) {
    var renamed by remember { mutableStateOf<String?>(null) }
    var focusReturningTo by remember { mutableStateOf<String?>(null) }
    val rowFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val finishRenaming = { name: String ->
        renamed = null
        focusReturningTo = name
    }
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
    LaunchedEffect(customEvents) { if (customEvents.none { it.name == renamed }) renamed = null }
    LaunchedEffect(customEvents, focusReturningTo) {
        val index = customEvents.indexOfFirst { it.name == focusReturningTo }
        if (index >= 0) {
            // The list lays the row out, under its new name, only in the frame after the rename.
            withFrameNanos { }
            listState.keepInView(index)
            rowFocus.requestFocus()
            focusReturningTo = null
        }
    }
    LazyColumn(state = listState) {
        items(customEvents, key = { it.name }) { customEvent ->
            val name = customEvent.name
            Box(
                modifier = Modifier.animateItem(
                    fadeInSpec = CreatorMotion.medium(),
                    placementSpec = CreatorMotion.medium(),
                    fadeOutSpec = CreatorMotion.short(),
                ),
            ) {
                if (name == renamed) {
                    NewNameField(
                        placeholder = Res.string.custom_event_name_placeholder,
                        initialName = name,
                        indent = 6.dp,
                        confirmLabel = Res.string.action_rename,
                        onCreate = { newName -> (if (newName == name) null else onRename(name, newName)).also { if (it == null) finishRenaming(newName) } },
                        onCancel = { finishRenaming(name) },
                    )
                } else {
                    CustomEventRow(
                        customEvent = customEvent,
                        isSelected = name == selected,
                        onClick = { onSelected(name) },
                        onRename = { renamed = name },
                        onDelete = { onDelete(name) },
                        modifier = if (name == focusReturningTo) Modifier.focusRequester(rowFocus) else Modifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomEventRow(
    customEvent: CustomEventDefinition,
    isSelected: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val menu = rememberRightClickMenuState()
    val hover = rememberHoverRevealState()
    val actions = listOfNotNull(
        LocalUsageFinder.current?.let { find -> ContextAction(stringResource(Res.string.action_find_usages), Res.drawable.ic_search) { find(RelationSubject.CustomEvent(customEvent.name)) } },
        renameAction(onRename),
        ContextAction(stringResource(Res.string.action_delete_custom_event), Res.drawable.ic_delete, isDestructive = true, onClick = onDelete),
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)
            .renamedByShortcut(actions)
            .clickable(onClick = onClick)
            .rightClickMenu(menu)
            .hoverReveal(hover)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = customEvent.name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            customEvent.description?.let { description ->
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        RowActionsButton(
            modifier = Modifier.revealedWhen(hover.isActive || menu.isOpen),
            menu = menu,
            actions = actions,
            label = Res.string.action_more_options,
        )
    }
}
