/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.ui.LocalBeatPlaying
import com.pandulapeter.kubrikoCreator.ui.components.BufferedTextField
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_play_from_this_beat
import kubriko.creator.generated.resources.beat_description
import kubriko.creator.generated.resources.beat_first_note
import kubriko.creator.generated.resources.beat_journal
import kubriko.creator.generated.resources.beat_journal_note
import kubriko.creator.generated.resources.beat_name_placeholder
import kubriko.creator.generated.resources.command_rename_beat
import kubriko.creator.generated.resources.ic_play
import org.jetbrains.compose.resources.stringResource

/**
 * What a beat is, above its Blocks: its name (renamed in place, with every Block and condition naming it), when it starts if it is
 * the storyline's first, what happens in it, what the player's journal says once it starts, and the page that describes it.
 */
@Composable
internal fun BeatSection(
    event: EventDefinition,
    scope: BlockScope,
    actions: BlockTypeEditorActions,
    modifier: Modifier = Modifier,
    nameState: RenamableNameState = rememberRenamableNameState(event.name.orEmpty()),
) = Column(
    modifier = modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    val name = event.name ?: return@Column
    Row(verticalAlignment = Alignment.CenterVertically) {
        RenamableName(
            modifier = Modifier.weight(1f),
            state = nameState,
            name = name,
            placeholder = Res.string.beat_name_placeholder,
            renameLabel = Res.string.command_rename_beat,
            onRename = { actions.renameBeat(name, it)?.toFieldError() },
            style = MaterialTheme.typography.titleMedium,
        )
        LocalBeatPlaying.current?.let { play -> IconActionButton(icon = Res.drawable.ic_play, label = Res.string.action_play_from_this_beat, onClick = { play(name) }) }
    }
    if (name == scope.ownBeatNames.firstOrNull()) QuietNote(Res.string.beat_first_note)
    BufferedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = event.description.orEmpty(),
        onValueChange = { actions.setBeatTexts(name, description = it) },
        label = stringResource(Res.string.beat_description),
    )
    BufferedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = event.journal.orEmpty(),
        onValueChange = { actions.setBeatTexts(name, journal = it) },
        label = stringResource(Res.string.beat_journal),
    )
    QuietNote(Res.string.beat_journal_note)
    BeatPageRow(page = event.page, onSelected = { actions.setBeatPage(name, it) })
}
