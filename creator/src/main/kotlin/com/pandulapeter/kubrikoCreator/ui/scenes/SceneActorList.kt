/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.scenes.ActorStateEdits
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.ui.components.CompactTextField
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.clearedByEscape
import com.pandulapeter.kubrikoCreator.ui.components.flashBackground
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_more_options
import kubriko.creator.generated.resources.scene_actor_count
import kubriko.creator.generated.resources.scene_actor_count_filtered
import kubriko.creator.generated.resources.scene_actor_named
import kubriko.creator.generated.resources.scene_actor_not_created
import kubriko.creator.generated.resources.scene_actor_search
import kubriko.creator.generated.resources.scene_marker
import kubriko.creator.generated.resources.scene_marker_named
import kubriko.creator.generated.resources.scene_settings_title
import kubriko.creator.generated.resources.scene_values_actor
import org.jetbrains.compose.resources.stringResource

/**
 * The Actors of the open Scene in the order they are added, by type, name, and ID, filtered by what is typed, for Scenes too
 * dense to click into. The selected one is scrolled to when it is selected elsewhere or starts to show, never because the
 * Scene changed, so the list can be browsed meanwhile. Those that couldn't be created ([uncreatedIds]) say so, and the rows
 * of the Actors [flash] names light up with it. The values the Scene gives a Manager type (an entry of one of
 * [managerTypeNames]) are named as such. A row's menu offers [rowActions] for the selection it is in, or for it alone,
 * which selects it.
 *
 * @param onSelect A click on one, which also asks to see it.
 * @param onSelectionChange The selection as Ctrl or Cmd, Shift, or opening a row's menu changed it.
 */
@Composable
internal fun SceneActorList(
    entries: List<SceneActorEntry>,
    uncreatedIds: Set<String>,
    selectedIds: List<String>,
    onSelect: (String) -> Unit,
    onSelectionChange: (List<String>) -> Unit,
    rowActions: @Composable (actorIds: List<String>) -> List<ContextAction>,
    modifier: Modifier = Modifier,
    flash: SceneFlash? = null,
    managerTypeNames: Set<String> = emptySet(),
) = Column(
    modifier = modifier,
) {
    var query by remember { mutableStateOf("") }
    val shown = remember(entries, query) { matchingSceneActors(entries, query) }
    val listState = rememberLazyListState()
    val lastSelectedId = selectedIds.lastOrNull()
    val isSelectedShown = remember(shown, lastSelectedId) { shown.any { it.id == lastSelectedId } }
    LaunchedEffect(lastSelectedId, query, isSelectedShown) {
        val index = shown.indexOfFirst { it.id == lastSelectedId }
        if (index >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == index }) listState.animateScrollToItem(index)
    }
    CompactTextField(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
            .clearedByEscape(query) { query = "" },
        value = query,
        onValueChange = { query = it },
        placeholder = stringResource(Res.string.scene_actor_search),
        isClearable = true,
    )
    Text(
        modifier = Modifier.padding(horizontal = 12.dp),
        text = if (shown.size == entries.size) {
            stringResource(Res.string.scene_actor_count, entries.size)
        } else {
            stringResource(Res.string.scene_actor_count_filtered, shown.size, entries.size)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val actorIds = remember(entries, managerTypeNames) { entries.filter { it.typeId != SceneSettingsCodeGenerator.SETTINGS_NAME && it.typeId !in managerTypeNames }.mapTo(HashSet()) { it.id } }
    val settingsTitle = stringResource(Res.string.scene_settings_title)
    LazyColumn(
        modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 4.dp),
        state = listState,
    ) {
        items(shown, key = { it.id }) { entry ->
            SceneActorRow(
                title = when (entry.typeId) {
                    SceneSettingsCodeGenerator.SETTINGS_NAME -> settingsTitle
                    SceneMarkerCode.NAME -> ActorStateEdits.nameOf(entry.state)?.let { stringResource(Res.string.scene_marker_named, it) } ?: stringResource(Res.string.scene_marker)
                    in managerTypeNames -> stringResource(Res.string.scene_values_actor, entry.typeId)
                    else -> SceneDocument.castMemberOf(entry.state) ?: ActorStateEdits.nameOf(entry.state)?.let { stringResource(Res.string.scene_actor_named, entry.typeId, it) } ?: entry.typeId
                },
                id = entry.id,
                isCreated = entry.id !in uncreatedIds,
                isSelected = entry.id in selectedIds,
                flash = flash?.takeIf { entry.id in it.actorIds }?.strength,
                actions = rowActions(menuTargetOf(selectedIds, entry.id)),
                onMenuOpened = { if (entry.id !in selectedIds) onSelectionChange(listOf(entry.id)) },
                onClick = { kind ->
                    if (kind == SelectionClick.PLAIN || entry.id !in actorIds) {
                        onSelect(entry.id)
                    } else {
                        onSelectionChange(listSelectionOf(selectedIds.filter { it in actorIds }, shown.map { it.id }.filter { it in actorIds }, entry.id, kind))
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SceneActorRow(
    title: String,
    id: String,
    isCreated: Boolean,
    isSelected: Boolean,
    flash: State<Float>?,
    actions: List<ContextAction>,
    onMenuOpened: () -> Unit,
    onClick: (SelectionClick) -> Unit,
) {
    val menu = rememberRightClickMenuState()
    val hover = rememberHoverRevealState()
    val currentOnMenuOpened by rememberUpdatedState(onMenuOpened)
    // Which keys the press that becomes a click held: a click made with the keyboard has no press, and is a plain one.
    val press = remember { arrayOf(SelectionClick.PLAIN) }
    LaunchedEffect(menu.isOpen) { if (menu.isOpen && actions.isNotEmpty()) currentOnMenuOpened() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)
            .then(if (flash == null) Modifier else Modifier.flashBackground(flash))
            .onPointerEvent(PointerEventType.Press) { press[0] = SelectionClick.of(it.keyboardModifiers) }
            .clickable { onClick(press[0].also { press[0] = SelectionClick.PLAIN }) }
            .rightClickMenu(menu)
            .hoverReveal(hover)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (isCreated) id else stringResource(Res.string.scene_actor_not_created, id),
                style = MaterialTheme.typography.bodySmall,
                color = if (isCreated) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (actions.isNotEmpty()) {
            RowActionsButton(
                modifier = Modifier.revealedWhen(hover.isActive || menu.isOpen),
                menu = menu,
                actions = actions,
                label = Res.string.action_more_options,
            )
        }
    }
}

/**
 * The Actors among [entries] whose type, name, or ID contains [query], in their order.
 */
internal fun matchingSceneActors(entries: List<SceneActorEntry>, query: String): List<SceneActorEntry> {
    val trimmed = query.trim()
    return if (trimmed.isEmpty()) entries else entries.filter { it.typeId.contains(trimmed, ignoreCase = true) || it.id.contains(trimmed, ignoreCase = true) || ActorStateEdits.nameOf(it.state)?.contains(trimmed, ignoreCase = true) == true || SceneDocument.castMemberOf(it.state)?.contains(trimmed, ignoreCase = true) == true }
}
