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
import org.jetbrains.compose.resources.stringResource

/**
 * Whether a saved game keeps the Properties of [definition], which it always does a storyline's.
 */
@Composable
internal fun SavedChoice(
    definition: ManagerTypeDefinition,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isStoryline = Storylines.beatNamesOf(definition).isNotEmpty()
    val isSaved = definition.isSaved || isStoryline
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = isSaved, enabled = !isStoryline, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = isSaved,
            onCheckedChange = null,
            enabled = !isStoryline,
        )
        Text(
            text = stringResource(if (isStoryline) Res.string.manager_type_is_saved_as_storyline else Res.string.manager_type_is_saved),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
