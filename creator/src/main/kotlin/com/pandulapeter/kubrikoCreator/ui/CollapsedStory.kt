/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.StoryReading
import kotlinx.coroutines.flow.StateFlow
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_expand_console
import kubriko.creator.generated.resources.ic_branch
import kubriko.creator.generated.resources.ic_conversation
import kubriko.creator.generated.resources.story_panel_over
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Where the [story] of the game that plays is, in as few words as the header of a collapsed console has room for: the beat of each
 * storyline, or that all are over, and the conversation being held. A click opens the console, whose [StoryPanel] tells the rest.
 */
@Composable
internal fun CollapsedStory(
    story: StateFlow<StoryReading?>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reading = story.collectAsState()
    // The facts change all the time, which nothing here shows.
    val beats by remember(reading) { derivedStateOf { reading.value?.storylines.orEmpty().mapNotNull { it.beat }.joinToString() } }
    val isOver by remember(reading) { derivedStateOf { reading.value?.storylines.orEmpty().let { storylines -> storylines.isNotEmpty() && storylines.all { it.isOver } } } }
    val conversation by remember(reading) { derivedStateOf { reading.value?.conversation?.name } }
    if (beats.isEmpty() && !isOver && conversation == null) return
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClickLabel = stringResource(Res.string.action_expand_console), role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (beats.isNotEmpty() || isOver) Place(Res.drawable.ic_branch, beats.ifEmpty { stringResource(Res.string.story_panel_over) }, Modifier.weight(1f, fill = false))
        conversation?.let { Place(Res.drawable.ic_conversation, it, Modifier.weight(1f, fill = false)) }
    }
}

@Composable
private fun Place(
    icon: DrawableResource,
    text: String,
    modifier: Modifier,
) = Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(modifier = Modifier.size(14.dp), painter = painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    Text(text = text, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
