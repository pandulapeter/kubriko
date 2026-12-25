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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.ui.LocalPlaceOpening
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_show_in_story
import kubriko.creator.generated.resources.ic_branch
import kubriko.creator.generated.resources.storyline_note
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Says in the editor of [definition] that it is a storyline, and leads to it in the Story overview; nothing for any other type, or
 * outside a workspace.
 *
 * @param shownBeat The beat its editor shows, if any, which is selected there.
 */
@Composable
internal fun StorylineLink(
    definition: BlockTypeDefinition,
    shownBeat: String?,
    modifier: Modifier = Modifier,
) {
    val places = LocalPlaceOpening.current
    if (!definition.isStoryline || !places.canOpenStory) return
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(14.dp),
            painter = painterResource(Res.drawable.ic_branch),
            contentDescription = null,
            tint = Accent.EVENT.color,
        )
        Text(
            modifier = Modifier.weight(1f, fill = false),
            text = stringResource(Res.string.storyline_note),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            modifier = Modifier.heightIn(max = 28.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            onClick = { places.openStory(definition.name, shownBeat) },
        ) {
            Text(text = stringResource(Res.string.action_show_in_story), color = Accent.EVENT.color, style = MaterialTheme.typography.labelLarge)
        }
    }
}
