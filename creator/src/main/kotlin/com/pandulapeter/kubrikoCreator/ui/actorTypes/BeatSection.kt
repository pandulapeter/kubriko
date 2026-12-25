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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.ui.components.BufferedTextField
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.beat_description
import kubriko.creator.generated.resources.beat_journal
import kubriko.creator.generated.resources.beat_name_placeholder
import kubriko.creator.generated.resources.command_rename_beat
import kubriko.creator.generated.resources.command_rename_conversation
import org.jetbrains.compose.resources.stringResource

/**
 * What a beat is, above its Blocks: its name (renamed in place, with every Block and condition naming it), what happens in it, and
 * what the player's journal says once it starts.
 */
@Composable
internal fun BeatSection(
    event: EventDefinition,
    actions: BlockTypeEditorActions,
    modifier: Modifier = Modifier,
) = Column(
    modifier = modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    val name = event.name ?: return@Column
    RenamableName(
        name = name,
        placeholder = Res.string.beat_name_placeholder,
        renameLabel = Res.string.command_rename_beat,
        onRename = { actions.renameBeat(name, it)?.toFieldError() },
        style = MaterialTheme.typography.titleMedium,
    )
    BufferedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = event.description.orEmpty(),
        onValueChange = { actions.setBeatTexts(name, description = it, journal = event.journal.orEmpty()) },
        label = stringResource(Res.string.beat_description),
    )
    BufferedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = event.journal.orEmpty(),
        onValueChange = { actions.setBeatTexts(name, description = event.description.orEmpty(), journal = it) },
        label = stringResource(Res.string.beat_journal),
    )
}
