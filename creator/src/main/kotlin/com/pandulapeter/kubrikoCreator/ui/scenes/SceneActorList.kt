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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.scenes.ActorStateEdits
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.ui.components.CompactTextField
import com.pandulapeter.kubrikoCreator.ui.components.flashBackground
import kubriko.creator.generated.resources.Res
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
 * dense to click into. The selected one is scrolled to whenever it is selected elsewhere, and those that couldn't be
 * created ([uncreatedIds]) say so. The rows of the Actors [flash] names light up with it. The values the Scene gives a
 * Manager type (an entry of one of [managerTypeNames]) are named as such.
 */
@Composable
internal fun SceneActorList(
    entries: List<SceneActorEntry>,
    uncreatedIds: Set<String>,
    selectedIds: List<String>,
    onSelect: (String) -> Unit,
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
    LaunchedEffect(lastSelectedId, shown) {
        val index = shown.indexOfFirst { it.id == lastSelectedId }
        if (index >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == index }) listState.animateScrollToItem(index)
    }
    CompactTextField(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
            .onPreviewKeyEvent { event ->
                (event.type == KeyEventType.KeyDown && event.key == Key.Escape && query.isNotEmpty()).also { if (it) query = "" }
            },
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
                    else -> ActorStateEdits.nameOf(entry.state)?.let { stringResource(Res.string.scene_actor_named, entry.typeId, it) } ?: entry.typeId
                },
                id = entry.id,
                isCreated = entry.id !in uncreatedIds,
                isSelected = entry.id in selectedIds,
                flash = flash?.takeIf { entry.id in it.actorIds }?.strength,
                onClick = { onSelect(entry.id) },
            )
        }
    }
}

@Composable
private fun SceneActorRow(
    title: String,
    id: String,
    isCreated: Boolean,
    isSelected: Boolean,
    flash: State<Float>?,
    onClick: () -> Unit,
) = Column(
    modifier = Modifier
        .fillMaxWidth()
        .background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)
        .then(if (flash == null) Modifier else Modifier.flashBackground(flash))
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 4.dp),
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
    )
}

/**
 * The Actors among [entries] whose type, name, or ID contains [query], in their order.
 */
internal fun matchingSceneActors(entries: List<SceneActorEntry>, query: String): List<SceneActorEntry> {
    val trimmed = query.trim()
    return if (trimmed.isEmpty()) entries else entries.filter { it.typeId.contains(trimmed, ignoreCase = true) || it.id.contains(trimmed, ignoreCase = true) || ActorStateEdits.nameOf(it.state)?.contains(trimmed, ignoreCase = true) == true }
}
