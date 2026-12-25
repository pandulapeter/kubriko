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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.pandulapeter.kubrikoCreator.workspace.Reveal
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace

/**
 * The game's storylines: an outline of them all with their beats, and beside it (under it in a narrow window) the map of
 * the one selected, below what the selected beat or storyline is. What to do about a story there isn't yet, without one. The
 * Blocks of a beat are edited in its Manager type's editor, which every beat leads to.
 *
 * @param revealed The storyline to select, asked for from elsewhere.
 */
@Composable
internal fun StoryOverview(
    types: List<BlockTypeDefinition>,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
    panelLayout: PanelLayout,
    modifier: Modifier = Modifier,
    revealed: Reveal? = null,
) {
    val storylines = remember(types) { storylinesOf(types) }
    var selected by remember { mutableStateOf<StoryPlace?>(null) }
    LaunchedEffect(revealed) {
        (revealed?.place as? RevealedPlace.Storyline)?.let { selected = StoryPlace(it.name) }
    }
    val shown = remember(selected, storylines) { selected.rowAmong(storylines) }
    if (shown == null) {
        StoryEmptyState(modifier)
        return
    }
    val actions = remember(onCommand, onCommandIfValid) { StoryActions(onCommand, onCommandIfValid) }
    val places = LocalPlaceOpening.current
    val open = { row: StoryRow -> places.open(CommandTarget.BlockType(row.storyline.name, eventIndex = row.beat?.eventIndex)) }
    val outline = @Composable { outlineModifier: Modifier ->
        StoryOutline(
            modifier = outlineModifier,
            storylines = storylines,
            selected = shown.place,
            onSelected = { selected = it },
            onOpen = { open(it) },
            actions = actions,
        )
    }
    val map = @Composable { mapModifier: Modifier ->
        Column(mapModifier.background(MaterialTheme.colorScheme.surface)) {
            StoryDetails(row = shown, onOpen = { open(shown) })
            HorizontalDivider()
            StoryMap(
                modifier = Modifier.fillMaxWidth().weight(1f),
                beats = shown.storyline.beats,
                selected = shown.beatIndex,
                onSelected = { index -> selected = StoryPlace(shown.storyline.name, shown.storyline.beats[index].name) },
            )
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
