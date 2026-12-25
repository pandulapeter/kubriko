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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.context.BeatWays
import com.pandulapeter.kubrikoCreator.ui.CuttableText
import com.pandulapeter.kubrikoCreator.ui.HealthHintsLine
import com.pandulapeter.kubrikoCreator.ui.LocalBeatPlaying
import com.pandulapeter.kubrikoCreator.ui.LocalPlaceOpening
import com.pandulapeter.kubrikoCreator.ui.actorTypes.QuietNote
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.scrollEdgeFades
import com.pandulapeter.kubrikoCreator.ui.summary
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_open_beat
import kubriko.creator.generated.resources.action_open_manager_type
import kubriko.creator.generated.resources.action_play_from_this_beat
import kubriko.creator.generated.resources.beat_first_note
import kubriko.creator.generated.resources.beat_page
import kubriko.creator.generated.resources.game_map_goes_on_with
import kubriko.creator.generated.resources.ic_play
import kubriko.creator.generated.resources.story_beat_can_end
import kubriko.creator.generated.resources.story_beat_ends
import kubriko.creator.generated.resources.story_beat_goes_on_with_one_of
import kubriko.creator.generated.resources.story_beat_stays
import kubriko.creator.generated.resources.story_facts
import kubriko.creator.generated.resources.story_facts_none
import kubriko.creator.generated.resources.story_order_note
import org.jetbrains.compose.resources.stringResource

/**
 * What [row] shows, above the map: a storyline with the facts it remembers and how its beats follow each other, or a beat with
 * what happens in it and what can come after it. What its height leaves no room for scrolls under its name.
 *
 * @param onOpen Goes to its editor.
 */
@Composable
internal fun StoryDetails(
    row: StoryRow,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) = Column(
    modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 10.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    val beat = row.beat
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            modifier = Modifier.weight(1f),
            text = row.name,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (beat != null) {
            LocalBeatPlaying.current?.let { play -> IconActionButton(icon = Res.drawable.ic_play, label = Res.string.action_play_from_this_beat, onClick = { play(beat.name) }) }
        }
        TextButton(onClick = onOpen) { Text(stringResource(if (beat == null) Res.string.action_open_manager_type else Res.string.action_open_beat)) }
    }
    val scroll = remember(row.key) { ScrollState(0) }
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .scrollEdgeFades(scroll, MaterialTheme.colorScheme.surface, length = 24.dp)
            .verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        WhatIsKnownOf(row)
    }
}

/**
 * What there is to say of what [row] shows besides its name, line by line in the caller's column.
 */
@Composable
private fun WhatIsKnownOf(row: StoryRow) {
    val beat = row.beat
    val event = beat?.let(row.storyline::eventOf)
    (if (event == null) row.storyline.type.description else event.description)?.takeIf { it.isNotBlank() }?.let { CuttableText(text = it, style = MaterialTheme.typography.bodyMedium, maxLines = 3) }
    if (beat == null) {
        val facts = row.storyline.type.properties
        QuietText(if (facts.isEmpty()) stringResource(Res.string.story_facts_none) else stringResource(Res.string.story_facts, facts.joinToString { it.name }))
        if (row.storyline.beats.isNotEmpty()) QuietNote(Res.string.story_order_note)
    } else {
        WhatFollows(beat, row.storyline)
        if (row.beatIndex == 0) QuietNote(Res.string.beat_first_note)
    }
    event?.page?.let { PageOfBeat(it) }
    val findings = findingsOf(row)
    if (findings.isNotEmpty()) {
        val places = LocalPlaceOpening.current
        HealthHintsLine(summary = remember(findings) { findings.summary() }, onOpen = { places.open(it) })
    }
}

/**
 * What can come after [beat], in words, as the map draws it.
 */
@Composable
private fun WhatFollows(beat: BeatWays, storyline: Storyline) {
    val names = beat.nextBeats.map { storyline.beats[it].name }
    if (names.isNotEmpty()) {
        QuietText(stringResource(if (names.size == 1) Res.string.game_map_goes_on_with else Res.string.story_beat_goes_on_with_one_of, names.joinToString()))
    }
    when {
        beat.canEndStory -> QuietNote(if (names.isEmpty()) Res.string.story_beat_ends else Res.string.story_beat_can_end)
        names.isEmpty() -> QuietNote(Res.string.story_beat_stays)
    }
}

@Composable
private fun PageOfBeat(page: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    val places = LocalPlaceOpening.current
    QuietText(stringResource(Res.string.beat_page))
    TextButton(
        modifier = Modifier.heightIn(max = 28.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
        onClick = { places.open(CommandTarget.Page(page)) },
    ) {
        Text(text = page, color = Accent.SCREENPLAY.color, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QuietText(text: String) = CuttableText(
    text = text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    maxLines = 2,
)
