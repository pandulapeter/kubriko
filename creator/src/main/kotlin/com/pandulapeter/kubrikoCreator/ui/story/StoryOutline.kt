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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.NewNameField
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.keepInView
import com.pandulapeter.kubrikoCreator.ui.listFocus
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
 * Every one of [storylines] with its beats under it, in the order the story goes through them, the [selected] one lit up. The
 * list holds the focus for its rows, with the keys at the selected one. A new beat is named in its row at once, and once a name
 * is typed, or left as it was with Escape, the keys are at its row again.
 *
 * @param state What the keys and the menus do here.
 * @param onOpen Goes to the editor of what a row shows.
 */
@Composable
internal fun StoryOutline(
    state: StoryOutlineState,
    storylines: List<Storyline>,
    selected: StoryPlace,
    onSelected: (StoryPlace) -> Unit,
    onOpen: (StoryRow) -> Unit,
    actions: StoryActions,
    listState: LazyListState,
    modifier: Modifier = Modifier,
) = Column(modifier) {
    val rows = remember(storylines) { storyRowsOf(storylines) }
    SideEffect { state.follow(StoryOutlineState.Shown(rows, selected, onSelected, onOpen, actions)) }
    PanelHeader(
        icon = Res.drawable.ic_branch,
        title = stringResource(Res.string.block_category_story),
        accent = Accent.EVENT,
    ) {
        LocalStorylineCreation.current?.let { creation -> IconActionButton(icon = Res.drawable.ic_add, label = Res.string.action_new_storyline, onClick = creation.ask) }
    }
    val selectedIndex = rows.indexOfFirst { it.place == selected }
    LaunchedEffect(selectedIndex, state.renamedKey) {
        // The list knows what is in view, and lays a row out under its new name, only in the frame after.
        withFrameNanos { }
        if (selectedIndex >= 0) listState.keepInView(selectedIndex)
    }
    LazyColumn(
        modifier = Modifier.listFocus(state.focus, state::onKeyEvent),
        state = listState,
    ) {
        items(rows, key = { it.key }) { row ->
            Box(Modifier.animateItem(fadeInSpec = CreatorMotion.medium(), placementSpec = CreatorMotion.medium(), fadeOutSpec = CreatorMotion.short())) {
                if (row.key == state.renamedKey) {
                    NewNameField(
                        placeholder = if (row.beat == null) Res.string.new_storyline_hint else Res.string.beat_name_placeholder,
                        initialName = row.name,
                        indent = if (row.beat == null) 6.dp else BEAT_INDENT,
                        confirmLabel = Res.string.action_rename,
                        onCreate = { newName -> state.rename(row, newName)?.toFieldError() },
                        onCancel = state::finishRenaming,
                    )
                } else {
                    val menu = remember { RightClickMenuState() }
                    DisposableEffect(state, row.key, menu) {
                        state.register(row.key, menu)
                        onDispose { state.register(row.key, null) }
                    }
                    StoryOutlineRow(
                        row = row,
                        isSelected = row.place == selected,
                        isAtKeys = state.focus.isHeld && row.place == selected,
                        menu = menu,
                        onClick = { state.onClicked(row) },
                        onOpen = { state.open(row) },
                        onNewBeat = { state.addBeat(row) },
                        onRename = { state.startRenaming(row) },
                        onChosen = { shortcut -> state.act(shortcut, row) },
                    )
                }
            }
        }
    }
}

/**
 * How far a beat is from the start of the outline, under the name of its storyline.
 */
internal val BEAT_INDENT = 24.dp
