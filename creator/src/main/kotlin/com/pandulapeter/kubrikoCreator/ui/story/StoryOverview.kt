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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.LocalPlaceOpening
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.components.PanelRow
import com.pandulapeter.kubrikoCreator.ui.components.PanelSplitter
import com.pandulapeter.kubrikoCreator.ui.components.PanelWidths.Panel
import com.pandulapeter.kubrikoCreator.ui.components.rememberPanelWidth
import com.pandulapeter.kubrikoCreator.ui.components.sidePanel
import com.pandulapeter.kubrikoCreator.ui.rememberMovable
import com.pandulapeter.kubrikoCreator.workspace.Reveal
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace

/**
 * The game's storylines: an outline of them all with their beats, and beside it (under it in a narrow window) the map of
 * the one selected, below what the selected beat or storyline is. What to do about a story there isn't yet, without one. The
 * Blocks of a beat are edited in its Manager type's editor, which every beat leads to.
 *
 * @param state Where the user is in it, kept while something else is shown.
 * @param revealed The storyline or beat to select, asked for from elsewhere.
 */
@Composable
internal fun StoryOverview(
    state: StoryOverviewState,
    types: List<BlockTypeDefinition>,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
    panelLayout: PanelLayout,
    modifier: Modifier = Modifier,
    revealed: Reveal? = null,
) {
    val listed = remember { ListedStorylines() }
    val storylines = remember(types) { listed.among(types) }
    LaunchedEffect(revealed) {
        (revealed?.place as? RevealedPlace.Storyline)?.let { state.select(StoryPlace(it.name, it.beat)) }
    }
    val shown = remember(state.selected, storylines) { state.selected.rowAmong(storylines) }
    if (shown == null) {
        StoryEmptyState(modifier)
        return
    }
    val actions = remember(onCommand, onCommandIfValid) { StoryActions(onCommand, onCommandIfValid, listed) }
    val outlineState = remember { StoryOutlineState() }
    val places = LocalPlaceOpening.current
    val open = { row: StoryRow -> places.open(CommandTarget.BlockType(row.storyline.name, eventIndex = row.beat?.eventIndex)) }
    val outline = rememberMovable { outlineModifier ->
        StoryOutline(
            modifier = outlineModifier,
            state = outlineState,
            storylines = storylines,
            selected = shown.place,
            onSelected = state::select,
            onOpen = { open(it) },
            actions = actions,
            listState = state.outlineScroll,
        )
    }
    val map = rememberMovable { mapModifier ->
        BoxWithConstraints(mapModifier.background(MaterialTheme.colorScheme.surface)) {
            val detailsHeight = maxHeight / 2
            Column(Modifier.fillMaxSize()) {
                StoryDetails(modifier = Modifier.heightIn(max = detailsHeight), row = shown, onOpen = { open(shown) })
                HorizontalDivider()
                if (shown.storyline.beats.isEmpty()) {
                    StoryWithoutBeats(modifier = Modifier.fillMaxWidth().weight(1f), onNewBeat = { outlineState.addBeat(shown) })
                } else {
                    StoryMap(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        beats = shown.storyline.beats,
                        selected = shown.beatIndex,
                        onSelected = { index -> state.select(StoryPlace(shown.storyline.name, shown.storyline.beats[index].name)) },
                        across = state.mapScrollAcross,
                        down = state.mapScrollDown,
                    )
                }
            }
        }
    }
    BoxWithConstraints(modifier) {
        if (maxWidth < NARROW_WIDTH) {
            Column(Modifier.fillMaxSize()) {
                outline(Modifier.fillMaxWidth().weight(1f).background(MaterialTheme.colorScheme.surfaceContainerLow))
                HorizontalDivider()
                map(Modifier.fillMaxWidth().weight(1.5f))
            }
        } else {
            val outlineWidth = rememberPanelWidth(Panel.STORY, panelLayout)
            val row = PanelRow(maxWidth, panelsInRow = 1)
            Row(Modifier.fillMaxSize()) {
                outline(Modifier.sidePanel(outlineWidth.widthIn(row)))
                PanelSplitter(outlineWidth, row)
                map(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

/**
 * How wide the overview has to be for the map to be beside the outline.
 */
private val NARROW_WIDTH = 640.dp
