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
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.FieldError
import com.pandulapeter.kubrikoCreator.ui.components.NewNameField
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_find_usages
import kubriko.creator.generated.resources.action_more_options
import kubriko.creator.generated.resources.action_rename
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.ic_search
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * One of what a [NamedItemList] lists: its name, which no other has, and what it is, if anybody said.
 */
internal data class NamedItem(
    val name: String,
    val description: String?,
)

/**
 * What a [NamedItemList] says of what it lists.
 */
internal data class NamedItemTexts(
    val title: StringResource,
    val none: StringResource,
    val namePlaceholder: StringResource,
    val delete: StringResource,
)

/**
 * The [items] of an editor showing one of them beside this list, by name, the [selected] one lit up. A click on one shows
 * it, and its menu (a right-click or its ⋮) renames it in its row, finds its usages, and deletes it. Once renamed, or left as
 * it was with Escape, the row has the focus again.
 *
 * @param subjectOf What an item's usages are of, by its name.
 * @param onRename Renames one to a name other than its own, or returns why the name can't be used.
 * @param newItem The button making a new one, telling its name once it is made, which is then typed over in its row.
 */
@Composable
internal fun NamedItemList(
    items: List<NamedItem>,
    icon: DrawableResource,
    texts: NamedItemTexts,
    selected: String?,
    subjectOf: (String) -> RelationSubject,
    onSelected: (String) -> Unit,
    onRename: (name: String, newName: String) -> FieldError?,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
    newItem: @Composable (onMade: (String) -> Unit) -> Unit,
) = Column(modifier = modifier) {
    var renamed by remember { mutableStateOf<String?>(null) }
    var made by remember { mutableStateOf<String?>(null) }
    var focusReturningTo by remember { mutableStateOf<String?>(null) }
    val rowFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val finishRenaming = { name: String ->
        renamed = null
        focusReturningTo = name
    }
    PanelHeader(
        icon = icon,
        title = stringResource(texts.title),
    ) {
        newItem { made = it }
    }
    if (items.isEmpty()) {
        Text(
            modifier = Modifier.padding(12.dp),
            text = stringResource(texts.none),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    LaunchedEffect(items) { if (items.none { it.name == renamed }) renamed = null }
    LaunchedEffect(items, made) {
        val index = items.indexOfFirst { it.name == made }
        if (index >= 0) {
            renamed = made
            withFrameNanos { }
            listState.keepInView(index)
            made = null
        }
    }
    LaunchedEffect(items, focusReturningTo) {
        val index = items.indexOfFirst { it.name == focusReturningTo }
        if (index >= 0) {
            // The list lays the row out, under its new name, only in the frame after the rename.
            withFrameNanos { }
            listState.keepInView(index)
            rowFocus.requestFocus()
            focusReturningTo = null
        }
    }
    LazyColumn(state = listState) {
        items(items, key = { it.name }) { item ->
            val name = item.name
            Box(
                modifier = Modifier.animateItem(
                    fadeInSpec = CreatorMotion.medium(),
                    placementSpec = CreatorMotion.medium(),
                    fadeOutSpec = CreatorMotion.short(),
                ),
            ) {
                if (name == renamed) {
                    NewNameField(
                        placeholder = texts.namePlaceholder,
                        initialName = name,
                        indent = 6.dp,
                        confirmLabel = Res.string.action_rename,
                        onCreate = { newName -> (if (newName == name) null else onRename(name, newName)).also { if (it == null) finishRenaming(newName) } },
                        onCancel = { finishRenaming(name) },
                    )
                } else {
                    NamedItemRow(
                        item = item,
                        subject = subjectOf(name),
                        deleteLabel = texts.delete,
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
private fun NamedItemRow(
    item: NamedItem,
    subject: RelationSubject,
    deleteLabel: StringResource,
    isSelected: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val menu = rememberRightClickMenuState()
    val hover = rememberHoverRevealState()
    val actions = listOfNotNull(
        LocalUsageFinder.current?.let { find -> ContextAction(stringResource(Res.string.action_find_usages), Res.drawable.ic_search) { find(subject) } },
        renameAction(onRename),
        ContextAction(stringResource(deleteLabel), Res.drawable.ic_delete, isDestructive = true, onClick = onDelete),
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
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            item.description?.let { description ->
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
