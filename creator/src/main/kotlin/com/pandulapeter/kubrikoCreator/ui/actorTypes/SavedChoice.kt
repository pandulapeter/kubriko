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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.Storylines
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.manager_type_is_saved
import kubriko.creator.generated.resources.manager_type_is_saved_as_storyline
import kubriko.creator.generated.resources.manager_type_is_saved_note
import org.jetbrains.compose.resources.stringResource

/**
 * Whether a saved game keeps the Properties of [definition], said rather than asked of a storyline, whose it always does, and what else
 * becomes of a game that is saved.
 */
@Composable
internal fun SavedChoice(
    definition: ManagerTypeDefinition,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) = Column(
    modifier = modifier.fillMaxWidth().padding(bottom = 6.dp),
) {
    if (Storylines.beatNamesOf(definition).isNotEmpty()) {
        Text(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            text = stringResource(Res.string.manager_type_is_saved_as_storyline),
            style = MaterialTheme.typography.bodySmall,
        )
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = definition.isSaved, role = Role.Checkbox, onValueChange = onChange)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = definition.isSaved,
                onCheckedChange = null,
            )
            Text(
                text = stringResource(Res.string.manager_type_is_saved),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
    QuietNote(Res.string.manager_type_is_saved_note, Modifier.padding(horizontal = 12.dp))
}
