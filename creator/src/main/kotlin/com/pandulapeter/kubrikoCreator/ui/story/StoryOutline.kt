/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.story

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.ListShortcut
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.NewNameField
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.ui.keepInView
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_new_storyline
import kubriko.creator.generated.resources.action_rename
import kubriko.creator.generated.resources.beat_name_placeholder
import kubriko.creator.generated.resources.block_category_story
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_branch
import kubriko.creator.generated.resources.new_storyline_hint
import org.jetbrains.compose.resources.stringResource

/**
 * Every one of [storylines] with its beats under it, in the order the story goes through them, the [selected] one lit up. A new
 * beat is named in its row at once, and a row renamed, or left as it was with Escape, has the focus again.
 *
 * @param onOpen Goes to the editor of what a row shows.
 */
@Composable
internal fun StoryOutline(
    storylines: List<Storyline>,
    selected: StoryPlace?,
    onSelected: (StoryPlace) -> Unit,
    onOpen: (StoryRow) -> Unit,
    actions: StoryActions,
    modifier: Modifier = Modifier,
) = Column(modifier) {
    val rows = remember(storylines) { storyRowsOf(storylines) }
    var renamed by remember { mutableStateOf<String?>(null) }
    var added by remember { mutableStateOf<StoryPlace?>(null) }
    var focusReturningTo by remember { mutableStateOf<StoryPlace?>(null) }
    val rowFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val selectedIndex = rows.indexOfFirst { it.place == selected }
    PanelHeader(
        icon = Res.drawable.ic_branch,
        title = stringResource(Res.string.block_category_story),
        accent = Accent.EVENT,
    ) {
        LocalStorylineCreation.current?.let { creation -> IconActionButton(icon = Res.drawable.ic_add, label = Res.string.action_new_storyline, onClick = creation.ask) }
    }
    LaunchedEffect(selectedIndex) {
        withFrameNanos { }
        if (selectedIndex >= 0) listState.keepInView(selectedIndex)
    }
    LaunchedEffect(rows, added) {
        rows.firstOrNull { it.place == added }?.let { row ->
            renamed = row.key
            added = null
        }
    }
    LaunchedEffect(rows, focusReturningTo) {
        val index = rows.indexOfFirst { it.place == focusReturningTo }
        if (index >= 0) {
            // The list lays the row out, under its new name, only in the frame after the rename.
            withFrameNanos { }
            listState.keepInView(index)
            rowFocus.requestFocus()
            focusReturningTo = null
        }
    }
    LazyColumn(state = listState) {
        items(rows, key = { it.key }) { row ->
            Box(Modifier.animateItem(fadeInSpec = CreatorMotion.medium(), placementSpec = CreatorMotion.medium(), fadeOutSpec = CreatorMotion.short())) {
                if (row.key == renamed) {
                    val finishRenaming = { place: StoryPlace ->
                        renamed = null
                        focusReturningTo = place
                    }
                    NewNameField(
                        placeholder = if (row.beat == null) Res.string.new_storyline_hint else Res.string.beat_name_placeholder,
                        initialName = row.name,
                        indent = if (row.beat == null) 6.dp else BEAT_INDENT,
                        confirmLabel = Res.string.action_rename,
                        onCreate = { newName ->
                            val rejection = actions.rename(row, newName)
                            if (rejection == null) {
                                val place = row.renamedTo(newName)
                                if (row.isHolding(selected)) onSelected(if (row.beat == null) place.copy(beat = selected?.beat) else place)
                                finishRenaming(place)
                            }
                            rejection?.toFieldError()
                        },
                        onCancel = { finishRenaming(row.place) },
                    )
                } else {
                    val onNewBeat = {
                        actions.addBeat(row.storyline, index = row.beatIndex ?: row.storyline.beats.lastIndex, storylines) { beat ->
                            val place = StoryPlace(row.storyline.name, beat)
                            onSelected(place)
                            added = place
                        }
                    }
                    StoryOutlineRow(
                        modifier = if (row.place == focusReturningTo) Modifier.focusRequester(rowFocus) else Modifier,
                        row = row,
                        isSelected = row.place == selected,
                        onClick = { onSelected(row.place) },
                        onOpen = { onOpen(row) },
                        onNewBeat = onNewBeat,
                        onRename = { renamed = row.key },
                        onShortcut = { shortcut -> actions.run(shortcut, row) },
                    )
                }
            }
        }
    }
}

/**
 * Does what [shortcut] asks of what [row] shows, returning whether it means anything there.
 */
private fun StoryActions.run(shortcut: ListShortcut, row: StoryRow): Boolean {
    when (shortcut) {
        ListShortcut.MOVE_UP -> moveBeat(row.storyline, row.beatIndex ?: return false, by = -1)
        ListShortcut.MOVE_DOWN -> moveBeat(row.storyline, row.beatIndex ?: return false, by = 1)
        ListShortcut.REMOVE -> delete(row)
        else -> return false
    }
    return true
}

/**
 * How far a beat is from the start of the outline, under the name of its storyline.
 */
internal val BEAT_INDENT = 24.dp
